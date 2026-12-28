package com.scryhat.armor;

import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/** That players see what their armor does with the settings of the server. Run it with {@code :fabric:runClientGametest}. */
public final class ArmorClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			context.waitFor(client -> client.level != null && client.player != null);
			waitForTooltip(context, "+2 Armor", true);
			server.runCommand("armor mode diminishing_share");
			server.runCommand("armor piece minecraft:iron_helmet armor 7.5");
			waitForTooltip(context, "+7.5 Armor", true);
			waitForTooltip(context, "Physical Resistance", false);
			server.runCommand("armor resistances on");
			waitForTooltip(context, "Physical Resistance", true);

			server.runCommand("gamemode survival @a");
			server.runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
			context.waitTicks(5);
			context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
			context.waitForScreen(InventoryScreen.class);
			// The middle of the helmet's slot: the inventory is 176x166, and in the middle of the screen.
			double[] slot = context.computeOnClient(client -> {
				var window = client.getWindow();
				double scale = window.getGuiScale();
				return new double[] {((window.getGuiScaledWidth() - 176) / 2.0 + 16) * scale, ((window.getGuiScaledHeight() - 166) / 2.0 + 16) * scale};
			});
			context.getInput().setCursorPos(slot[0], slot[1]);
			context.waitTicks(5);
			context.takeScreenshot("armor-tooltip");
			context.setScreen(() -> null);

			server.runCommand("armor preset vanilla");
			waitForTooltip(context, "+2 Armor", true);
			waitForTooltip(context, "Physical Resistance", false);
		}
	}

	private static void waitForTooltip(ClientGameTestContext context, String text, boolean expected) {
		context.waitFor(client -> new ItemStack(Items.IRON_HELMET)
				.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL).stream()
				.map(Component::getString).collect(Collectors.joining("\n")).contains(text) == expected);
	}
}
