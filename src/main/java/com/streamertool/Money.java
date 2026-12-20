package com.streamertool;

import java.util.Locale;

/** Parses and formats amounts like 1.5k, 2m, $3,200, 1b. */
public final class Money {
	private Money() {}

	public static long parse(String raw) {
		if (raw == null) throw new NumberFormatException("empty");
		String s = raw.trim().toLowerCase(Locale.ROOT).replace("$", "").replace(",", "").replace(" ", "");
		if (s.isEmpty()) throw new NumberFormatException("empty");
		double mult = 1;
		char last = s.charAt(s.length() - 1);
		switch (last) {
			case 'k' -> mult = 1_000d;
			case 'm' -> mult = 1_000_000d;
			case 'b' -> mult = 1_000_000_000d;
			case 't' -> mult = 1_000_000_000_000d;
			default -> { }
		}
		if (mult != 1) s = s.substring(0, s.length() - 1);
		return Math.round(Double.parseDouble(s) * mult);
	}

	public static String format(long v) {
		boolean neg = v < 0;
		double a = Math.abs((double) v);
		String out;
		if (a >= 1e12) out = trim(a / 1e12) + "T";
		else if (a >= 1e9) out = trim(a / 1e9) + "B";
		else if (a >= 1e6) out = trim(a / 1e6) + "M";
		else if (a >= 1e3) out = trim(a / 1e3) + "K";
		else out = String.valueOf((long) a);
		return (neg ? "-" : "") + "$" + out;
	}

	private static String trim(double d) {
		String s = String.format(Locale.ROOT, "%.2f", d);
		if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
		return s;
	}
}
