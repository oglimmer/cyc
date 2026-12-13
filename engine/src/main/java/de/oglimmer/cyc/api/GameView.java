package de.oglimmer.cyc.api;

import de.oglimmer.cyc.util.PublicAPI;
import lombok.AllArgsConstructor;

/** The first argument of every hook in a v2 script (export default { daily(game, stats) {...} }). */
@AllArgsConstructor
public class GameView {

	private final Company company;
	private final DebugAdapter console;

	@PublicAPI
	public Company getCompany() {
		return company;
	}

	@PublicAPI
	public DebugAdapter getConsole() {
		return console;
	}

	/** Days played so far, counted over all years. 1 on the first business day. */
	@PublicAPI
	public int getDay() {
		return company.getGame().getCurrentDay();
	}

	/** Months started so far, counted over all years. 1 in the first month, 0 during the first launch. */
	@PublicAPI
	public int getMonth() {
		return company.getGame().getCurrentMonth();
	}
}
