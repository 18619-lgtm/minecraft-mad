package com.streamertool;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks a stream auction. Bids come from chat ("!bid 500k" typed by anyone whose
 * message shows up in your game chat) or from /dst bid add. It only displays; it never
 * sends anything to the server.
 */
public class BidManager {
	public record Bid(String name, long amount) {}

	// "!bid 1.5m" / "!bid $200,000"
	private static final Pattern BID = Pattern.compile("!bid\\s+\\$?([0-9][0-9.,]*\\s*[kmbtKMBT]?)");
	// first thing that looks like "Name:" / "Name »" / "<Name>"
	private static final Pattern NAME = Pattern.compile("(\\w{3,16})\\s*[:»>]");

	public boolean active = false;
	public String item = "";
	public long startingBid = 0;
	public long endAtMillis = 0; // 0 = no timer
	public final List<Bid> bids = new ArrayList<>();
	public Bid lastWinner = null;
	public String lastItem = "";

	public void start(String item, int seconds, long startingBid) {
		this.item = item;
		this.startingBid = startingBid;
		this.bids.clear();
		this.active = true;
		this.endAtMillis = seconds > 0 ? System.currentTimeMillis() + seconds * 1000L : 0;
	}

	public Bid top() {
		Bid best = null;
		for (Bid b : bids) if (best == null || b.amount > best.amount) best = b;
		return best;
	}

	/** @return an error/feedback string, or null if ok */
	public String add(String name, long amount) {
		if (!active) return "No auction running.";
		Bid top = top();
		long min = top == null ? startingBid : top.amount + 1;
		if (amount < min) return "Bid too low (needs at least " + Money.format(min) + ").";
		bids.add(new Bid(name, amount));
		return null;
	}

	public String undo() {
		if (bids.isEmpty()) return "Nothing to undo.";
		bids.remove(bids.size() - 1);
		return null;
	}

	public Bid end() {
		lastWinner = top();
		lastItem = item;
		active = false;
		endAtMillis = 0;
		return lastWinner;
	}

	public long secondsLeft() {
		if (endAtMillis == 0) return -1;
		return Math.max(0, (endAtMillis - System.currentTimeMillis()) / 1000);
	}

	public void tick() {
		if (active && endAtMillis != 0 && System.currentTimeMillis() >= endAtMillis) end();
	}

	public void onChat(String text) {
		if (!active) return;
		Matcher b = BID.matcher(text);
		if (!b.find()) return;
		String before = text.substring(0, b.start());
		Matcher n = NAME.matcher(before);
		String name = null;
		while (n.find()) name = n.group(1); // last name-looking token before the "!bid"
		if (name == null) return;
		try {
			add(name, Money.parse(b.group(1)));
		} catch (NumberFormatException ignored) { }
	}
}
