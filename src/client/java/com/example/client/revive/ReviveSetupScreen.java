package com.example.client.revive;

import com.example.EvolvingThreats;
import com.example.client.mixin.CreateWorldScreenInvoker;
import com.example.extended.ExtendedFeatures;
import com.example.revive.PlayerRevive;
import com.example.revive.ReviveWorldSetup;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Asked after Create World: turn revive on or off, and how many seconds the body can wait.
 * The mod name is shown at the top so the player knows where this setting comes from.
 */
public class ReviveSetupScreen extends Screen {

	// Logo texture: copy of art/evolving-threats-logo.png in textures/gui/sprites/revive/logo.png.
	private static final Identifier LOGO = EvolvingThreats.id("revive/logo");
	// Logo size on screen in GUI pixels. Keep the 2:1 shape of the image. Bigger number = bigger logo.
	private static final int LOGO_WIDTH = 128;
	private static final int LOGO_HEIGHT = 64;
	// Vertical gap between the rows, in GUI pixels. Bigger number = more space between them.
	private static final int ROW_GAP = 20;
	// Empty space under the Back button, in GUI pixels. Bigger number = the button sits higher.
	private static final int BOTTOM_PAD = 16;

	private final CreateWorldScreen parent;
	private boolean enabled;
	private boolean extended;
	private EditBox secondsBox;

	public ReviveSetupScreen(CreateWorldScreen parent) {
		super(Component.translatable("revive.evolving-threats.setup.title"));
		this.parent = parent;
		this.enabled = false;
		this.extended = ExtendedFeatures.DEFAULT_ON;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int y = startY();

		this.addRenderableWidget(CycleButton.onOffBuilder(this.extended)
				.withTooltip(OptionInstance.cachedConstantTooltip(
						Component.translatable("extended.evolving-threats.setup.tooltip")))
				.create(cx - 100, y, 200, 20, Component.translatable("extended.evolving-threats.setup.toggle"),
						(button, value) -> this.extended = value));

		int reviveY = y + 24;
		this.addRenderableWidget(CycleButton.onOffBuilder(this.enabled)
				.create(cx - 100, reviveY, 200, 20, Component.translatable("revive.evolving-threats.setup.toggle"),
						(button, value) -> this.enabled = value));

		// The two explanation lines sit under the toggle (drawn in extractRenderState), so the rest moves down.
		int secondsY = reviveY + 62;
		this.secondsBox = new EditBox(this.font, cx - 100, secondsY, 200, 20,
				Component.translatable("revive.evolving-threats.setup.seconds"));
		this.secondsBox.setMaxLength(3);
		this.secondsBox.setValue(Integer.toString(PlayerRevive.DEFAULT_SECONDS));
		this.addRenderableWidget(this.secondsBox);

		this.addRenderableWidget(Button.builder(Component.translatable("revive.evolving-threats.setup.continue"),
				button -> confirm()).bounds(cx - 100, secondsY + ROW_GAP + 20, 200, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.back"),
				button -> this.minecraft.gui.setScreen(this.parent)).bounds(cx - 100, secondsY + 2 * ROW_GAP + 40, 200, 20).build());
	}

	/** Top of the first button. Moves the menu up when Back would sit on the bottom edge. */
	private int startY() {
		int y = this.height / 2 - 50;
		int backY = y + 24 + 62 + 2 * ROW_GAP + 40;
		int overflow = backY + 20 + BOTTOM_PAD - this.height;
		if (overflow > 0) {
			y -= overflow;
		}
		return Math.max(y, LOGO_HEIGHT + 6);
	}

	private void confirm() {
		int seconds = PlayerRevive.DEFAULT_SECONDS;
		try {
			seconds = Integer.parseInt(this.secondsBox.getValue().trim());
		} catch (NumberFormatException ignored) {
			seconds = PlayerRevive.DEFAULT_SECONDS;
		}
		ExtendedFeatures.remember(this.extended);
		ReviveWorldSetup.remember(this.enabled, seconds);
		ReviveWorldSetup.skipNextPrompt = true;
		this.minecraft.gui.setScreen(this.parent);
		((CreateWorldScreenInvoker) this.parent).evolvingthreats$onCreate();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int reviveY = startY() + 24;
		// Mod logo at the top of the screen, so the player knows where this setting comes from.
		graphics.blitSprite(GuiPipeline.TEXTURED, LOGO, this.width / 2 - LOGO_WIDTH / 2, 2, LOGO_WIDTH, LOGO_HEIGHT);
		// Short explanation of what "revive" means, right under the toggle button.
		graphics.centeredText(this.font,
				Component.translatable("revive.evolving-threats.setup.explain1"),
				this.width / 2, reviveY + 26, 0xFFA0A0A0);
		graphics.centeredText(this.font,
				Component.translatable("revive.evolving-threats.setup.explain2"),
				this.width / 2, reviveY + 36, 0xFFA0A0A0);
		graphics.centeredText(this.font,
				Component.translatable("revive.evolving-threats.setup.seconds"),
				this.width / 2, reviveY + 52, 0xFFA0A0A0);
	}
}
