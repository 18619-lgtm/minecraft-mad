package com.streamertool;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class StreamerToolClient implements ClientModInitializer {
	public static boolean enabled = true;
	public static final MoneyTracker money = new MoneyTracker();
	public static final BidManager bids = new BidManager();
	public static final PaymentTracker pays = new PaymentTracker();
	public static boolean chatDebug = false;
	public static boolean payBids = true; // payments count as bids while an auction runs

	private static KeyBinding toggleKey;
	private int tickCounter = 0;

	@Override
	public void onInitializeClient() {
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.donutstreamertool.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.donutstreamertool"));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.wasPressed()) {
				enabled = !enabled;
				if (client.player != null) {
					client.player.sendMessage(Text.literal("§6[Streamer Tool] " + (enabled ? "§aON" : "§cOFF")), true);
				}
			}
			if (!enabled) return;
			bids.tick();
			if (++tickCounter >= 20) { // once per second
				tickCounter = 0;
				money.tick(client);
			}
		});

		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!enabled || overlay) return;
			String s = message.getString();
			if (s.startsWith("[ST]")) return;
			MinecraftClient mc = MinecraftClient.getInstance();
			if (chatDebug && s.contains("$") && mc.player != null) {
				mc.player.sendMessage(Text.literal("[ST] " + s), false);
			}
			PaymentTracker.Payment p = pays.onChat(s);
			if (p != null && payBids && bids.active) bids.add(p.name(), p.amount());
			bids.onChat(s);
		});
		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) -> {
			if (enabled) bids.onChat(message.getString());
		});

		HudRenderCallback.EVENT.register(StreamerToolClient::renderHud);
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> registerCommands(dispatcher));
	}

	// ---------------------------------------------------------------- HUD

	private static void renderHud(DrawContext ctx, net.minecraft.client.render.RenderTickCounter tick) {
		if (!enabled) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.options.hudHidden || mc.player == null) return;

		List<String> lines = new ArrayList<>();
		lines.add("§6§lDonutSMP Streamer Tool");
		lines.add("§7Balance: §a" + (money.balance < 0 ? "?" : Money.format(money.balance)));
		long g = money.gained();
		lines.add("§7Session: " + (g >= 0 ? "§a+" : "§c") + Money.format(g) + " §8(" + money.sessionTime() + ")");
		lines.add("§7Rate: §f" + Money.format(money.perHour()) + "/hr");
		lines.add("§7Earned from payments: §a" + Money.format(pays.total));
		int shown = 0;
		for (var e : pays.top(3)) {
			lines.add("§8 • §f" + e.getKey() + " §7" + Money.format(e.getValue()));
			shown++;
		}

		if (bids.active) {
			lines.add("");
			lines.add("§e§lAUCTION: §f" + bids.item);
			BidManager.Bid top = bids.top();
			if (top == null) lines.add("§7No bids (start " + Money.format(bids.startingBid) + ")");
			else lines.add("§7Top: §a" + Money.format(top.amount()) + " §7by §f" + top.name());
			long left = bids.secondsLeft();
			if (left >= 0) lines.add("§7Time left: §f" + left / 60 + ":" + String.format("%02d", left % 60));
			int from = Math.max(0, bids.bids.size() - 4);
			for (int i = bids.bids.size() - 1; i >= from; i--) {
				BidManager.Bid b = bids.bids.get(i);
				lines.add("§8 • §7" + b.name() + " §f" + Money.format(b.amount()));
			}
		} else if (bids.lastWinner != null) {
			lines.add("");
			lines.add("§e§lSOLD: §f" + bids.lastItem);
			lines.add("§a" + bids.lastWinner.name() + " §7won for §a" + Money.format(bids.lastWinner.amount()));
		}

		var tr = mc.textRenderer;
		int w = 0;
		for (String l : lines) w = Math.max(w, tr.getWidth(l));
		int x = 6, y = 6, pad = 4;
		ctx.fill(x - pad, y - pad, x + w + pad, y + lines.size() * 10 + pad - 1, 0x90000000);
		int yy = y;
		for (String l : lines) {
			ctx.drawText(tr, l, x, yy, 0xFFFFFF, true);
			yy += 10;
		}
	}

	// ---------------------------------------------------------------- commands

	private static int say(CommandContext<FabricClientCommandSource> c, String msg) {
		c.getSource().sendFeedback(Text.literal("§6[Streamer Tool] §f" + msg));
		return 1;
	}

	private static void registerCommands(com.mojang.brigadier.CommandDispatcher<FabricClientCommandSource> d) {
		d.register(literal("dst")
			.then(literal("toggle").executes(c -> {
				enabled = !enabled;
				return say(c, enabled ? "ON" : "OFF");
			}))
			.then(literal("money")
				.then(literal("reset").executes(c -> {
					money.reset();
					return say(c, "Session reset.");
				}))
				.then(literal("auto").executes(c -> {
					money.setAuto();
					return say(c, "Reading balance from the scoreboard again.");
				}))
				.then(literal("set").then(argument("amount", StringArgumentType.word()).executes(c -> {
					try {
						money.setManual(Money.parse(StringArgumentType.getString(c, "amount")));
						return say(c, "Balance set to " + Money.format(money.balance) + " (manual mode, use /dst money auto to go back).");
					} catch (NumberFormatException e) {
						return say(c, "Couldn't read that amount. Try 1500000, 1.5m or 250k.");
					}
				}))))
			.then(literal("pay")
				.then(literal("reset").executes(c -> {
					pays.reset();
					return say(c, "Payment total reset.");
				}))
				.then(literal("undo").executes(c -> {
					String err = pays.undo();
					return say(c, err == null ? "Last payment removed." : err);
				}))
				.then(literal("bids").executes(c -> {
					payBids = !payBids;
					return say(c, "Payments count as bids during an auction: " + (payBids ? "ON" : "OFF"));
				}))
				.then(literal("add")
					.then(argument("name", StringArgumentType.word())
						.then(argument("amount", StringArgumentType.word()).executes(c -> {
							try {
								long amt = Money.parse(StringArgumentType.getString(c, "amount"));
								String name = StringArgumentType.getString(c, "name");
								pays.log.add(new PaymentTracker.Payment(name, amt));
								pays.total += amt;
								pays.byPlayer.merge(name, amt, Long::sum);
								return say(c, "Payment added.");
							} catch (NumberFormatException e) {
								return say(c, "Couldn't read that amount.");
							}
						})))))
			.then(literal("chatlog").executes(c -> {
				chatDebug = !chatDebug;
				return say(c, "Showing raw server lines that contain a $: " + (chatDebug ? "ON" : "OFF"));
			}))
			.then(literal("bid")
				.then(literal("start")
					.then(argument("seconds", IntegerArgumentType.integer(0, 86400))
						.then(argument("startingBid", StringArgumentType.word())
							.then(argument("item", StringArgumentType.greedyString()).executes(c -> {
								try {
									long start = Money.parse(StringArgumentType.getString(c, "startingBid"));
									bids.start(StringArgumentType.getString(c, "item"),
										IntegerArgumentType.getInteger(c, "seconds"), start);
									return say(c, "Auction started. Bids: type !bid <amount> in chat or /dst bid add <name> <amount>.");
								} catch (NumberFormatException e) {
									return say(c, "Bad starting bid. Usage: /dst bid start <seconds, 0=no timer> <startingBid> <item>");
								}
							})))))
				.then(literal("add")
					.then(argument("name", StringArgumentType.word())
						.then(argument("amount", StringArgumentType.word()).executes(c -> {
							try {
								String err = bids.add(StringArgumentType.getString(c, "name"),
									Money.parse(StringArgumentType.getString(c, "amount")));
								return say(c, err == null ? "Bid added." : err);
							} catch (NumberFormatException e) {
								return say(c, "Couldn't read that amount.");
							}
						}))))
				.then(literal("undo").executes(c -> {
					String err = bids.undo();
					return say(c, err == null ? "Last bid removed." : err);
				}))
				.then(literal("end").executes(c -> {
					BidManager.Bid w = bids.end();
					return say(c, w == null ? "Auction ended with no bids."
						: "Sold to " + w.name() + " for " + Money.format(w.amount()) + ".");
				}))
				.then(literal("clear").executes(c -> {
					bids.active = false;
					bids.bids.clear();
					bids.lastWinner = null;
					return say(c, "Auction cleared.");
				})))
			.executes(c -> say(c, "/dst toggle | money <reset|auto|set amt> | pay <reset|undo|add name amt|bids> | chatlog | bid <start secs startBid item|add name amt|undo|end|clear>")));
	}
}
