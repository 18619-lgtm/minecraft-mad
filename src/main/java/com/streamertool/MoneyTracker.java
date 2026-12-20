package com.streamertool;

import net.minecraft.client.MinecraftClient;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads your balance from the sidebar scoreboard (read-only, nothing is sent to the server)
 * and tracks session gain and $/hour. You can also set the balance by hand with /dst money set.
 */
public class MoneyTracker {
	// Matches lines like "Money $1.5M" or "Balance: 2,300,000"
	private static final Pattern LINE = Pattern.compile(
		"(?i)(?:money|balance|bal)\\D{0,6}\\$?\\s*([0-9][0-9.,]*\\s*[kmbt]?)");

	public long balance = -1;
	public long startBalance = -1;
	public long sessionStartMillis = System.currentTimeMillis();
	public boolean manual = false;

	public void reset() {
		startBalance = balance;
		sessionStartMillis = System.currentTimeMillis();
	}

	public void setManual(long value) {
		manual = true;
		balance = value;
		reset();
	}

	public void setAuto() {
		manual = false;
		balance = -1;
		startBalance = -1;
	}

	public void tick(MinecraftClient client) {
		if (manual || client.world == null) return;
		try {
			Scoreboard sb = client.world.getScoreboard();
			ScoreboardObjective obj = sb.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
			if (obj == null) return;
			for (ScoreboardEntry e : sb.getScoreboardEntries(obj)) {
				Team team = sb.getScoreHolderTeam(e.owner());
				String line = Team.decorateName(team, e.name()).getString();
				Matcher m = LINE.matcher(line);
				if (m.find()) {
					long v = Money.parse(m.group(1));
					balance = v;
					if (startBalance < 0) reset();
					return;
				}
			}
		} catch (Exception ignored) {
			// never crash the client because of a weird scoreboard line
		}
	}

	public long gained() {
		return (balance < 0 || startBalance < 0) ? 0 : balance - startBalance;
	}

	public long perHour() {
		long ms = System.currentTimeMillis() - sessionStartMillis;
		if (ms < 10_000) return 0;
		return (long) (gained() * (3_600_000d / ms));
	}

	public String sessionTime() {
		long s = (System.currentTimeMillis() - sessionStartMillis) / 1000;
		return String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
	}
}
