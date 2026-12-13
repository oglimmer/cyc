package de.oglimmer.cyc.web;

import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.Date;
import java.util.Locale;

import org.springframework.stereotype.Component;

/** Number and date formats for the templates, like the old JSTL fmt tags: ${@fmt.currency(x)}. */
@Component("fmt")
public class Fmt {

	public String currency(Number n) {
		if (n == null) {
			return "";
		}
		return NumberFormat.getCurrencyInstance(Locale.US).format(n.doubleValue());
	}

	public String number(Number n) {
		return number(n, 3);
	}

	public String number(Number n, int maxFractionDigits) {
		if (n == null || Double.isNaN(n.doubleValue()) || Double.isInfinite(n.doubleValue())) {
			return "-";
		}
		NumberFormat f = NumberFormat.getNumberInstance(Locale.US);
		f.setMaximumFractionDigits(maxFractionDigits);
		return f.format(n.doubleValue());
	}

	public String percent(Number n) {
		if (n == null || Double.isNaN(n.doubleValue()) || Double.isInfinite(n.doubleValue())) {
			return "-";
		}
		return NumberFormat.getPercentInstance(Locale.US).format(n.doubleValue());
	}

	/** Division like JSP EL: always floating point, x/0 gives Infinity or NaN and no exception. */
	public double div(Number a, Number b) {
		return a == null || b == null ? Double.NaN : a.doubleValue() / b.doubleValue();
	}

	/** Months in play, rounded like the old fmt:formatNumber maxFractionDigits="0". */
	public double months(int days) {
		return Math.rint(days / 30.0);
	}

	public String dateTime(Date d) {
		return d == null ? "" : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM, Locale.US).format(d);
	}

	public String shortDateTime(Date d) {
		return d == null ? "" : DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM, Locale.US).format(d);
	}
}
