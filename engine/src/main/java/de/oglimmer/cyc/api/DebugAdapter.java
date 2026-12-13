package de.oglimmer.cyc.api;

import java.util.HashMap;
import java.util.Map;

import lombok.AccessLevel;
import lombok.Getter;

import lombok.Value;

@Value
public class DebugAdapter {

	private Game game;
	private GameResult gameResult;
	private String name;

	/** console.stat names to custom statistic slots, in the order the script first used them. */
	@Getter(AccessLevel.NONE)
	private Map<String, Integer> statSlots = new HashMap<>();

	public void println(String str) {
		gameResult.getCreateNotExists(name).addDebug(str);
	}

	/** console.log("cash:", company.cash) style: any number of values, joined by spaces. */
	public void log(Object... parts) {
		StringBuilder sb = new StringBuilder();
		for (Object part : parts) {
			if (sb.length() > 0) {
				sb.append(' ');
			}
			sb.append(part);
		}
		println(sb.toString());
	}

	/**
	 * Stores today's value for the custom statistic with this name. The first 5 names get slots 0 .. 4; more names are
	 * ignored. Do not mix with setDayStatistic(type, ...) in one script: both use the same slots.
	 */
	public void stat(String description, Number value) {
		Integer type = statSlots.get(description);
		if (type == null) {
			if (statSlots.size() >= 5) {
				return;
			}
			type = statSlots.size();
			statSlots.put(description, type);
			setDayStatisticDescription(type, description);
		}
		setDayStatistic(type, value);
	}

	public void setDayStatisticDescription(int type, String description) {
		gameResult.getCreateNotExists(name).getStatistics().setCustomStatisticsName(type, description);
	}

	public void setDayStatistic(int type, Number value) {
		if (value == null) {
			value = 0D;
		}
		gameResult.getCreateNotExists(name).getStatistics().setCustomStatistics(game.getCurrentDay(), type, value.doubleValue());
	}
}
