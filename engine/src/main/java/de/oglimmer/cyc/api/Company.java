package de.oglimmer.cyc.api;

import java.util.ArrayList;
import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Value;

import de.oglimmer.cyc.collections.CycCollections;
import de.oglimmer.cyc.collections.JavaScriptList;
import de.oglimmer.cyc.util.ExceptionConverter;
import de.oglimmer.cyc.util.PublicAPI;

@Slf4j
public class Company implements ICompany {

	public Runnable launch;
	public CallbackFunction doDaily;
	public Runnable doWeekly;
	public Runnable doMonthly;
	public CallbackFunction realEstateAgent;
	public CallbackFunction foodDelivery;

	@Getter(AccessLevel.PACKAGE)
	private Game game;

	@Getter
	private String name;

	@Getter
	private double cash;

	@Getter
	private HumanResources humanResources = new HumanResources();

	@Getter
	private Grocer grocer;

	@Getter
	private Menu menu;

	private List<Establishment> establishments = new ArrayList<>();

	/** This player's JavaScript world; package-private, so scripts cannot see it. */
	Context jsContext;

	/** v2 scripts only: the `export default` object and the `game` argument for its hooks. Null for v1 scripts. */
	Value hooks;
	GameView view;

	public Company(Game game, String name, Grocer grocer) {
		this.game = game;
		this.name = name;
		this.grocer = grocer;
		this.menu = new Menu(this, game);
		this.cash = game.getConstants().getStartCredit();
		game.getResult().getCreateNotExists(name).getStatistics().addCash(game.getCurrentDay(), cash);
	}

	void incCash(double change) {
		assert change >= 0;
		assert cash > -1;
		if (cash <= -1) {
			log.error("{} got money even if bankrupt", name);
		} else {
			cash += change;
			game.getResult().getCreateNotExists(name).getStatistics().addCash(game.getCurrentDay(), cash);
		}
	}

	void decCash(int change) throws OutOfMoneyException {
		assert change >= 0;
		assert cash > -1;
		if (cash - change < 0) {
			setBankrupt();
			game.getResult().getCreateNotExists(name).getStatistics().addCash(game.getCurrentDay(), cash);
			throw new OutOfMoneyException(this);
		}
		cash -= change;
		game.getResult().getCreateNotExists(name).getStatistics().addCash(game.getCurrentDay(), cash);
	}
	
	@PublicAPI
	public JavaScriptList<Establishment> getEstablishments() {
		return CycCollections.unmodifiableList(establishments);
	}

	@PublicAPI
	public JavaScriptList<Establishment> getEstablishments(String city) {
		List<Establishment> cityList = new ArrayList<>();
		for (Establishment est : establishments) {
			if (est.getAddress().startsWith(city)) {
				cityList.add(est);
			}
		}
		return CycCollections.unmodifiableList(cityList);
	}

	List<Establishment> getEstablishmentsInt() {
		return establishments;
	}

	boolean isBankrupt() {
		return cash == -1;
	}

	@Override
	public String toString() {
		return "Company [name=" + name + "]";
	}

	void setBankruptFromError(String formattedStackTrace) {
		game.getResult().getErrors().add(getName());
		game.getResult().getCreateNotExists(getName()).setDebug(new StringBuilder(formattedStackTrace));
		setBankrupt();
	}

	private void setBankrupt() {
		log.debug("{} became bankrupt on {}", name, game.getCurrentDay());
		game.getResult().getCreateNotExists(getName()).setBankruptOnDay(game.getCurrentDay());
		cash = -1;
	}

	void paySalaries() {
		try {
			for (Employee e : getHumanResources().getEmployees()) {
				game.getResult().getCreateNotExists(getName()).addTotalOnSalaries(e.getJobPosition().toString(), e.getSalary());
				decCash(e.getSalary());
				log.debug("{} payed ${} for {}", getName(), e.getSalary(), e.getName());
			}
		} catch (OutOfMoneyException e) {
			log.debug("Company {} is bankrupt", e.getCompany());
		}
	}

	void payRents() {
		try {
			for (Establishment e : establishments) {
				if (e.isRented()) {
					game.getResult().getCreateNotExists(getName()).addTotalOnRent(e.getLeaseCost());
					decCash(e.getLeaseCost());
					log.debug("{} payed ${} for {}", getName(), e.getLeaseCost(), e.getAddress());
				}
			}
		} catch (OutOfMoneyException e) {
			log.debug("Company {} is bankrupt", e.getCompany());
		}
	}

	void callLaunch() {
		if (hooks != null) {
			callHook("launch", "launch");
		} else if (launch != null) {
			runScript("launch", launch);
		}
	}

	void callWeekly() {
		if (hooks != null) {
			callHook("weekly", "weekly");
		} else if (doWeekly != null) {
			runScript("weekly", doWeekly);
		}
	}

	void callDaily() {
		DailyStatistics stats = game.getDailyStatisticsManager().getLastDay(this);
		if (hooks != null) {
			callHook("daily", "daily", stats);
		} else if (doDaily != null) {
			runScript("daily", () -> doDaily.run(stats));
		}
	}

	void callMonthly() {
		if (hooks != null) {
			callHook("monthly", "monthly");
		} else if (doMonthly != null) {
			runScript("monthly", doMonthly);
		}
	}

	void callHiringProcessCompany(ApplicationProfiles ap) {
		if (hooks != null) {
			callHook("hiring", "hiringProcess", ap);
		} else if (humanResources.hiringProcess != null) {
			runScript("hiringProcess", () -> humanResources.hiringProcess.run(ap));
		}
	}

	void callRealEstateAgent(RealEstateProfiles ap) {
		if (hooks != null) {
			callHook("realEstate", "realEstateAgent", ap);
		} else if (realEstateAgent != null) {
			runScript("realEstateAgent", () -> realEstateAgent.run(ap));
		}
	}

	void callFoodDelivery(FoodDelivery fd) {
		log.debug("Food delivery for {} = {}", name, fd);
		if (hooks != null) {
			callHook("foodDelivery", "foodDelivery", fd);
		} else if (foodDelivery != null) {
			runScript("foodDelivery", () -> foodDelivery.run(fd));
		}
	}

	/**
	 * Calls hook(game, arg) on a v2 script's `export default` object, if the script has that hook. The lookup runs
	 * inside runScript, because a getter or Proxy in the player's object is player code too.
	 */
	private void callHook(String hook, String handler, Object... arg) {
		runScript(handler, () -> {
			if (hooks.canInvokeMember(hook)) {
				Object[] args = new Object[arg.length + 1];
				args[0] = view;
				System.arraycopy(arg, 0, args, 1, arg.length);
				hooks.invokeMember(hook, args);
			}
		});
	}

	/**
	 * Runs one call into this player's script. A script error (or running too long) makes the player bankrupt. A
	 * GameException thrown by the game API (e.g. out of money) is not the script's fault and is ignored.
	 */
	void runScript(String handler, Runnable call) {
		try {
			ThreadLocal.setCompany(this);
			long time = System.nanoTime();
			game.getSandbox().call(jsContext, call);
			game.getResult().getCreateNotExists(getName()).addRunTime(handler, System.nanoTime() - time);
		} catch (PolyglotException e) {
			if (!(e.isHostException() && e.asHostException() instanceof GameException)) {
				String formattedStackTrace = e.isCancelled()
						? "Exceeded runtime of " + ScriptSandbox.maxRuntimeMillis / 1000 + " seconds in " + handler
						: ExceptionConverter.convertToString(e);
				game.getResult().addError(formattedStackTrace);
				log.error("Failed to call the company." + handler + " handler. Player " + name + " bankrupt", e);
				setBankruptFromError(formattedStackTrace);
			}
		} finally {
			ThreadLocal.resetCompany();
		}
	}

	double getTotalAssets() {
		double totalAssets = cash;
		if (totalAssets > -1) {
			for (Establishment est : establishments) {
				if (!est.isRented()) {
					totalAssets += est.getSalePrice();
				}
			}
		}
		return totalAssets;
	}

	void payCredit() {
		try {
			log.debug("Company {} paid the initial bank credit ${}", name, game.getConstants().getCreditPayback());
			decCash(game.getConstants().getCreditPayback());
		} catch (OutOfMoneyException e) {
			log.debug("Company [] is bankrupt", e.getCompany());
		}
	}

}
