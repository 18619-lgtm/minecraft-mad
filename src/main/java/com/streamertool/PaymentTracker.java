package com.streamertool;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks money other players pay you (/pay), read from chat/system messages your client receives.
 * Display only, nothing is sent to the server.
 */
public class PaymentTracker {
	public record Payment(String name, long amount) {}

	private static final String AMT = "\\$?\\s*(?<amt>[0-9][0-9.,]*\\s*[kKmMbBtT]?)";
	private static final Pattern[] PATTERNS = {
		// "Steve paid you $500K"  /  "Steve has sent you $1,000"
		Pattern.compile("(?i)(?<name>\\w{3,16})\\s+(?:has\\s+)?(?:paid|sent|gave)\\s+you\\s+" + AMT),
		// "You received $500K from Steve"
		Pattern.compile("(?i)you\\s+(?:have\\s+)?received\\s+" + AMT + "\\s+from\\s+(?<name>\\w{3,16})"),
	};

	public long total = 0;
	public final List<Payment> log = new ArrayList<>();
	public final Map<String, Long> byPlayer = new LinkedHashMap<>();

	/** @return the payment if this line was one, otherwise null */
	public Payment onChat(String text) {
		for (Pattern p : PATTERNS) {
			Matcher m = p.matcher(text);
			if (!m.find()) continue;
			try {
				long amount = Money.parse(m.group("amt"));
				if (amount <= 0) return null;
				String name = m.group("name");
				Payment pay = new Payment(name, amount);
				log.add(pay);
				total += amount;
				byPlayer.merge(name, amount, Long::sum);
				return pay;
			} catch (NumberFormatException ignored) {
				return null;
			}
		}
		return null;
	}

	public List<Map.Entry<String, Long>> top(int n) {
		List<Map.Entry<String, Long>> l = new ArrayList<>(byPlayer.entrySet());
		l.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
		return l.size() > n ? l.subList(0, n) : l;
	}

	public void reset() {
		total = 0;
		log.clear();
		byPlayer.clear();
	}

	public String undo() {
		if (log.isEmpty()) return "Nothing to undo.";
		Payment p = log.remove(log.size() - 1);
		total -= p.amount();
		byPlayer.merge(p.name(), -p.amount(), Long::sum);
		if (byPlayer.get(p.name()) <= 0) byPlayer.remove(p.name());
		return null;
	}
}
