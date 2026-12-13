package de.oglimmer.cyc.api;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.Value;

import de.oglimmer.cyc.IDataBackend;
import de.oglimmer.cyc.api.Constants.Mode;
import de.oglimmer.cyc.model.GameRun;
import de.oglimmer.cyc.model.User;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Game {

	/**
	 * A script with a line that starts with `export default` is a v2 script (an ES module). All other scripts are v1.
	 * shortcut: `export default` at a line start inside a block comment also counts; parse the script if that bites.
	 */
	static final Pattern V2_SCRIPT = Pattern.compile("^\\s*export\\s+default\\b", Pattern.MULTILINE);

	private IDataBackend dataProvider;

	@Getter(AccessLevel.PACKAGE)
	private Grocer grocer = new Grocer(this);

	@Getter(AccessLevel.PACKAGE)
	private Collection<Company> companies = new ArrayList<>();

	@Getter(AccessLevel.PACKAGE)
	private GameRun gameRun = new GameRun();

	@Getter(AccessLevel.PACKAGE)
	private List<City> cities = new ArrayList<>();

	@Getter
	private final int totalYear;
	@Getter
	private final int totalMonth;
	@Getter
	private final int totalDay;
	@Getter(AccessLevel.PACKAGE)
	@Setter(AccessLevel.PACKAGE)
	private int currentDay;
	@Getter(AccessLevel.PACKAGE)
	@Setter(AccessLevel.PACKAGE)
	private int currentMonth;

	@Getter(AccessLevel.PACKAGE)
	private Constants constants;

	@Getter(AccessLevel.PACKAGE)
	private Collection<Cache<?>> caches = new HashSet<>();

	@Getter(AccessLevel.PACKAGE)
	private DailyStatisticsManager dailyStatisticsManager = new DailyStatisticsManager();

	@Getter(AccessLevel.PACKAGE)
	private ScriptSandbox sandbox;

	public Game(Mode mode, IDataBackend dataProvider) {
		this.dataProvider = dataProvider;
		this.constants = new Constants(mode);
		this.totalYear = constants.getRuntimeYear();
		this.totalMonth = constants.getRuntimeMonth();
		this.totalDay = constants.getRuntimeDay();
	}

	public GameRun executeGame(List<User> userList) {

		gameRun.setStartTime(new Date());

		try (ScriptSandbox sb = new ScriptSandbox()) {
			sandbox = sb;

			readScripts(userList);

			createCities();

			allYears();
		}

		calcResults();

		if (constants.getMode() == Mode.FULL) {
			dataProvider.writeGameResults(gameRun);
		}

		log.debug("Run completed in {} millies.", gameRun.getEndTime().getTime() - gameRun.getStartTime().getTime());

		return gameRun;
	}

	void createCities() {
		for (int i = cities.size(); i < constants
				.getNumberCities(Math.max(companies.size(), getNumberTotalEstablishments())); i++) {
			String city = constants.getCity(cities);
			cities.add(new City(city, this));
			log.debug("Created city={}", city);
		}
	}

	private int getNumberTotalEstablishments() {
		int totalEst = 0;
		for (Company company : companies) {
			totalEst += company.getEstablishmentsInt().size();
		}
		return totalEst;
	}

	private void calcResults() {
		for (Company c : companies) {
			if (c.isBankrupt()) {
				log.debug("{} became bankrupt.", c.getName());
			} else {
				log.debug("{} got ${}", c.getName(), c.getCash());
			}
		}

		for (Company company : companies) {
			gameRun.getParticipants().add(company.getName());

			gameRun.getResult().getCreateNotExists(company.getName()).setTotalAssets(company.getTotalAssets());
		}

		gameRun.setEndTime(new Date());
	}

	private void allYears() {
		currentDay = 0;
		currentMonth = 0;
		Year year = new Year(this);
		for (int yearCount = 1; yearCount <= totalYear; yearCount++) {
			year.processYear(yearCount);
		}
		gameRun.getResult().setTotalDays(currentDay);
		year.close();
	}

	private void readScripts(List<User> userList) {
		for (User user : userList) {
			Company company = new Company(this, user.getUsername(), grocer);
			DebugAdapter console = new DebugAdapter(this, gameRun.getResult(), company.getName());
			company.jsContext = sandbox.newContext(company, console);
			String code = user.getMainJavaScript();
			if (V2_SCRIPT.matcher(code).find()) {
				readV2Script(company, console, code);
			} else {
				Source source = Source.newBuilder("js", code, company.getName()).buildLiteral();
				company.runScript("init", () -> company.jsContext.eval(source));
			}
			if (!company.isBankrupt()) {
				getResult().getCreateNotExists(company.getName()).setCode(user.getMainJavaScript());
			}
			companies.add(company);
		}
	}

	private void readV2Script(Company company, DebugAdapter console, String code) {
		Source source = Source.newBuilder("js", code, company.getName() + ".mjs")
				.mimeType("application/javascript+module").buildLiteral();
		Value[] exports = new Value[1];
		company.runScript("init", () -> {
			company.jsContext.eval(ScriptSandbox.V2_PRELUDE);
			exports[0] = company.jsContext.eval(source);
		});
		if (company.isBankrupt()) {
			return;
		}
		Value hooks = exports[0] == null ? null : exports[0].getMember("default");
		if (hooks == null || !hooks.hasMembers()) {
			company.setBankruptFromError(
					"export default must be an object with your hooks, like: export default { daily(game, stats) {} }");
			return;
		}
		company.hooks = hooks;
		company.view = new GameView(company, console);
	}

	GameResult getResult() {
		return gameRun.getResult();
	}

}
