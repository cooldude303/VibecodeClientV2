package com.flexclient.gui;

import java.awt.Color;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import com.flexclient.FlexClientClient;
import com.flexclient.config.Config;
import com.flexclient.module.AimAssist;
import com.flexclient.module.Highlighter;
import com.flexclient.module.Hitbox;
import com.flexclient.module.Module;
import com.flexclient.module.NpcAssist;
import com.flexclient.module.Modules;

/** The menu: a list of modules, and a settings page for modules that have one. */
public class ClickGuiScreen extends Screen {
	private static final int WIDTH = 272;
	private static final int HEADER = 38;
	private static final int PADDING = 10;
	private static final int ROW = 38;
	private static final int MAX_LIST_HEIGHT = 196;
	private static final int SETTINGS_HEIGHT = 300;

	private static final int PANEL = 0xF20D0D0F;
	private static final int PANEL_EDGE = 0xFF343438;
	private static final int CARD = 0xFF171719;
	private static final int CARD_HOVER = 0xFF222225;
	private static final int TEXT = 0xFFF4F4F5;
	private static final int MUTED = 0xFF929297;
	private static final int TRACK_OFF = 0xFF45454A;
	private static final int HAIRLINE = 0xFF29292D;

	private static final float[][] PRESETS = {
			{Highlighter.DEFAULT_HUE, Highlighter.DEFAULT_SATURATION, Highlighter.DEFAULT_BRIGHTNESS}, // orchid
			{0.50F, 0.70F, 1.0F}, // aqua
			{0.60F, 0.65F, 1.0F}, // sky
			{0.36F, 0.65F, 1.0F}, // mint
			{0.13F, 0.75F, 1.0F}, // amber
			{0.98F, 0.65F, 1.0F}, // coral
			{0.0F, 0.0F, 1.0F}, // white
	};

	/** The module whose settings are showing, or null for the module list. */
	private Module selected;
	/** 0-2 = highlighter, 3-4 = NPC, 5-7 = Aim Assist range/speed/FOV, -1 = idle. */
	private int dragging = -1;
	private int scroll;

	public ClickGuiScreen() {
		super(Component.literal("Flex Client"));
	}

	/** Grows with the number of modules, then scrolls. */
	private int listHeight() {
		return Math.min(MAX_LIST_HEIGHT, HEADER + 8 + Modules.ALL.size() * ROW);
	}

	private int panelHeight() {
		return selected == null ? listHeight() : SETTINGS_HEIGHT;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - panelHeight()) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		// A light dim with no blur, so highlights stay visible while you tune the colour.
		graphics.fill(0, 0, width, height, 0x50000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		int x = left();
		int y = top();
		// Layered shadow and fine edge give the panel depth without introducing colour.
		rounded(graphics, x - 5, y - 5, WIDTH + 10, panelHeight() + 10, 0x35000000);
		rounded(graphics, x, y, WIDTH, panelHeight(), PANEL);
		rounded(graphics, x, y, WIDTH, panelHeight(), PANEL_EDGE);
		graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + panelHeight() - 1, PANEL);
		graphics.fill(x + PADDING, y + HEADER - 1, x + WIDTH - PADDING, y + HEADER, HAIRLINE);

		if (selected == null) {
			drawList(graphics, mouseX, mouseY, x, y);
		} else {
			drawSettings(graphics, mouseX, mouseY, x, y);
		}
	}

	private void drawList(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x, int y) {
		graphics.text(font, "FLEX CLIENT", x + PADDING, y + 9, TEXT, false);
		graphics.text(font, "MODULES", x + PADDING, y + 23, MUTED, false);
		String hint = "R-CLICK  ·  SETTINGS";
		graphics.text(font, hint, x + WIDTH - PADDING - font.width(hint), y + 16, MUTED, false);

		int rowY = y + HEADER + 8 - scroll;
		graphics.enableScissor(x, y + HEADER, x + WIDTH, y + listHeight() - 6);

		for (Module module : Modules.ALL) {
			boolean hover = inside(mouseX, mouseY, x + PADDING, rowY, WIDTH - 2 * PADDING, ROW - 4);
			rounded(graphics, x + PADDING, rowY, WIDTH - 2 * PADDING, ROW - 4, hover ? CARD_HOVER : CARD);
			graphics.text(font, module.name().toUpperCase(Locale.ROOT), x + PADDING + 10, rowY + 5, TEXT, false);
			graphics.text(font, module.description(), x + PADDING + 10, rowY + 20, MUTED, false);

			if (module.hasSettings()) {
				graphics.text(font, "›", x + WIDTH - PADDING - 40, rowY + 11, hover ? TEXT : MUTED, false);
			}

			toggle(graphics, x + WIDTH - PADDING - 28, rowY + 10, module.isEnabled());
			rowY += ROW;
		}

		graphics.disableScissor();
	}

	private void drawSettings(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x, int y) {
		boolean backHover = inside(mouseX, mouseY, x + 4, y + 4, 24, 22);
		graphics.text(font, "‹", x + PADDING + 2, y + 14, backHover ? TEXT : MUTED, false);
		graphics.text(font, selected.name().toUpperCase(Locale.ROOT), x + PADDING + 16, y + 14, TEXT, false);
		toggle(graphics, x + WIDTH - PADDING - 20, y + 10, selected.isEnabled());

		if (selected instanceof AimAssist aim) {
			graphics.text(font, "AIM MODE", x + PADDING, y + 46, MUTED, false);
			settingButton(graphics, mouseX, mouseY, y + 60, "Mode", aim.mode.label());
			graphics.text(font, "AIM SPEED", x + PADDING, y + 91, MUTED, false);
			doubleSlider(graphics, 6, aim.speed, AimAssist.MIN_SPEED, AimAssist.MAX_SPEED,
					String.format(Locale.ROOT, "%.2fx", aim.speed));
			graphics.text(font, "AIM RANGE", x + PADDING, y + 135, MUTED, false);
			doubleSlider(graphics, 5, aim.range, AimAssist.MIN_RANGE, AimAssist.MAX_RANGE,
					String.format(Locale.ROOT, "%.1f blocks", aim.range));
			graphics.text(font, "AIM FOV", x + PADDING, y + 181, MUTED, false);
			doubleSlider(graphics, 7, aim.fov, AimAssist.MIN_FOV, AimAssist.MAX_FOV,
					String.format(Locale.ROOT, "%.0f°", aim.fov));
			option(graphics, mouseX, mouseY, y + 230, "Silent Aim", aim.silentAim);
			graphics.text(font, "Single-player only", x + PADDING, y + 267, MUTED, false);
			return;
		}

		if (selected instanceof Hitbox hitbox) {
			graphics.text(font, "HITBOX SIZE", x + PADDING, y + 48, MUTED, false);
			doubleSlider(graphics, 8, hitbox.size, Hitbox.MIN_SIZE, Hitbox.MAX_SIZE,
					String.format(Locale.ROOT, "%.2fx", hitbox.size));
			graphics.text(font, "1.00x = vanilla size", x + PADDING, y + 98, MUTED, false);
			graphics.text(font, "Other players · single-player only", x + PADDING, y + 120, MUTED, false);
			return;
		}

		if (selected instanceof NpcAssist npc) {
			graphics.text(font, "ATTACK RANGE", x + PADDING, y + 48, MUTED, false);
			doubleSlider(graphics, 3, npc.range, NpcAssist.MIN_RANGE, NpcAssist.MAX_RANGE,
					String.format(Locale.ROOT, "%.1f blocks", npc.range));
			graphics.text(font, "MINIMUM CHARGE", x + PADDING, y + 98, MUTED, false);
			doubleSlider(graphics, 4, npc.chargeThreshold, NpcAssist.MIN_CHARGE, NpcAssist.MAX_CHARGE,
					String.format(Locale.ROOT, "%.0f%%", npc.chargeThreshold * 100.0F));
			graphics.text(font, "ATTACK SPEED", x + PADDING, y + 150, MUTED, false);
			graphics.text(font, "Vanilla · held item attributes", x + PADDING, y + 164, TEXT, false);
			graphics.text(font, "COOLDOWN", x + PADDING, y + 184, MUTED, false);
			graphics.text(font, "Vanilla · synced automatically", x + WIDTH - PADDING - font.width("Vanilla · synced automatically"), y + 184, TEXT, false);
			return;
		}

		if (selected instanceof Highlighter h) {
			for (int i = 0; i < PRESETS.length; i++) {
				int sx = swatchX(i);
				int color = argb(PRESETS[i][0], PRESETS[i][1], PRESETS[i][2]);
				if (color == h.color()) rounded(graphics, sx - 2, y + 38, 20, 20, TEXT);
				rounded(graphics, sx, y + 40, 16, 16, color);
			}
			slider(graphics, 0, "Hue", h.hue);
			slider(graphics, 1, "Saturation", h.saturation);
			slider(graphics, 2, "Brightness", h.brightness);
			String hex = String.format(Locale.ROOT, "#%06X", h.color() & 0xFFFFFF);
			graphics.text(font, hex, x + PADDING, y + 144, MUTED, false);
			String reset = "reset";
			boolean resetHover = inside(mouseX, mouseY, x + WIDTH - PADDING - 34, y + 140, 34, 16);
			graphics.text(font, reset, x + WIDTH - PADDING - font.width(reset), y + 144, resetHover ? TEXT : MUTED, false);
			option(graphics, mouseX, mouseY, y + 160, "Tracer lines", h.tracers);
			option(graphics, mouseX, mouseY, y + 184, "Player counter", h.counter);
		}
	}

	private void slider(GuiGraphicsExtractor graphics, int index, String label, float value) {
		Highlighter h = Modules.HIGHLIGHTER;
		int x = left() + PADDING;
		int y = sliderY(index);
		int trackWidth = WIDTH - 2 * PADDING;
		graphics.text(font, label, x, y, MUTED, false);

		// The track is a live gradient showing what each position would look like.
		for (int i = 0; i < trackWidth; i++) {
			float t = i / (float) (trackWidth - 1);
			int color = switch (index) {
				case 0 -> argb(t, h.saturation, h.brightness);
				case 1 -> argb(h.hue, t, h.brightness);
				default -> argb(h.hue, h.saturation, t);
			};
			graphics.fill(x + i, y + 12, x + i + 1, y + 18, color);
		}

		int knob = x + Math.round(value * (trackWidth - 4));
		rounded(graphics, knob, y + 10, 4, 10, TEXT);
	}


	private void doubleSlider(GuiGraphicsExtractor graphics, int index, double value, double min, double max, String display) {
		int x = left() + PADDING;
		int y = switch (index) {
			case 3 -> top() + 68;
			case 4 -> top() + 118;
			case 5 -> top() + 158;
			case 7 -> top() + 204;
			case 8 -> top() + 74;
			default -> top() + 114;
		};
		int trackWidth = WIDTH - 2 * PADDING;
		graphics.text(font, display, x + trackWidth - font.width(display), y - 20, TEXT, false);
		rounded(graphics, x, y, trackWidth, 5, TRACK_OFF);
		float fraction = (float) ((value - min) / (max - min));
		graphics.fill(x, y, x + Math.round(fraction * trackWidth), y + 5, 0xFFE5E5E8);
		int knob = x + Math.round(fraction * (trackWidth - 8));
		rounded(graphics, knob, y - 3, 8, 11, TEXT);
	}

	private void option(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int y, String label, boolean on) {
		int x = left() + PADDING;
		boolean hover = inside(mouseX, mouseY, x, y, WIDTH - 2 * PADDING, 20);
		rounded(graphics, x, y, WIDTH - 2 * PADDING, 22, hover ? CARD_HOVER : CARD);
		graphics.text(font, label, x + 10, y + 7, TEXT, false);
		toggle(graphics, x + WIDTH - 2 * PADDING - 30, y + 5, on);
	}

	private void settingButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int y, String label, String value) {
		int x = left() + PADDING;
		boolean hover = inside(mouseX, mouseY, x, y, WIDTH - 2 * PADDING, 24);
		rounded(graphics, x, y, WIDTH - 2 * PADDING, 24, hover ? CARD_HOVER : CARD);
		graphics.text(font, label, x + 10, y + 8, TEXT, false);
		graphics.text(font, value + "  ›", x + WIDTH - 2 * PADDING - font.width(value + "  ›") - 9, y + 8, TEXT, false);
	}

	private void toggle(GuiGraphicsExtractor graphics, int x, int y, boolean on) {
		long phase = (System.nanoTime() / 1_000_000L) % 1200L;
		int glow = on ? 0xFFE5E5E8 : TRACK_OFF;
		if (on && phase < 600L) glow = 0xFFF5F5F6;
		rounded(graphics, x, y, 22, 12, glow);
		rounded(graphics, on ? x + 12 : x + 2, y + 2, 8, 8, on ? 0xFF111113 : 0xFFB7B7BC);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		boolean leftClick = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
		boolean rightClick = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		if (!leftClick && !rightClick) return false;

		return selected == null ? clickList(mx, my, rightClick) : leftClick && clickSettings(mx, my);
	}

	private boolean clickList(double mx, double my, boolean rightClick) {
		int x = left();
		int y = top();
		if (my < y + HEADER || my >= y + listHeight() - 6) return false;

		int rowY = y + HEADER + 8 - scroll;

		for (Module module : Modules.ALL) {
			if (inside(mx, my, x + PADDING, rowY, WIDTH - 2 * PADDING, ROW - 4)) {

				if (module.hasSettings() && rightClick) {
					selected = module;
				} else if (!rightClick) {
					module.setEnabled(!module.isEnabled());
					Config.save();
				}

				return true;
			}

			rowY += ROW;
		}

		return false;
	}

	private boolean clickSettings(double mx, double my) {
		int x = left();
		int y = top();

		if (inside(mx, my, x + 4, y + 4, 24, 22)) {
			back();
			return true;
		}

		if (inside(mx, my, x + WIDTH - PADDING - 22, y + 8, 24, 14)) {
			selected.setEnabled(!selected.isEnabled());
			Config.save();
			return true;
		}

		if (selected instanceof AimAssist aim) {
			if (inside(mx, my, x + PADDING, y + 60, WIDTH - 2 * PADDING, 24)) {
				AimAssist.AimMode[] modes = AimAssist.AimMode.values();
				aim.mode = modes[(aim.mode.ordinal() + 1) % modes.length];
				Config.save();
				return true;
			}
			if (inside(mx, my, x + PADDING, y + 152, WIDTH - 2 * PADDING, 16)) {
				dragging = 5;
				drag(mx);
				return true;
			}
			if (inside(mx, my, x + PADDING, y + 108, WIDTH - 2 * PADDING, 16)) {
				dragging = 6;
				drag(mx);
				return true;
			}
			if (inside(mx, my, x + PADDING, y + 198, WIDTH - 2 * PADDING, 16)) {
				dragging = 7;
				drag(mx);
				return true;
			}
			if (inside(mx, my, x + PADDING, y + 230, WIDTH - 2 * PADDING, 22)) {
				aim.silentAim = !aim.silentAim;
				Config.save();
				return true;
			}
			return false;
		}

		if (selected instanceof Hitbox) {
			if (inside(mx, my, x + PADDING, y + 64, WIDTH - 2 * PADDING, 16)) {
				dragging = 8;
				drag(mx);
				return true;
			}
			return false;
		}

		if (selected instanceof NpcAssist npc) {
			if (inside(mx, my, x + PADDING, y + 64, WIDTH - 2 * PADDING, 16)) {
				dragging = 3;
				drag(mx);
				return true;
			}
			if (inside(mx, my, x + PADDING, y + 114, WIDTH - 2 * PADDING, 16)) {
				dragging = 4;
				drag(mx);
				return true;
			}
			return false;
		}

		if (selected instanceof Highlighter h) {
			if (inside(mx, my, x + PADDING, y + 160, WIDTH - 2 * PADDING, 20)) {
				h.tracers = !h.tracers;
			} else if (inside(mx, my, x + PADDING, y + 184, WIDTH - 2 * PADDING, 20)) {
				h.counter = !h.counter;
			} else if (inside(mx, my, x + WIDTH - PADDING - 34, y + 140, 34, 16)) {
				applyPreset(PRESETS[0]);
			} else {
				for (int i = 0; i < PRESETS.length; i++) {
					if (inside(mx, my, swatchX(i), y + 40, 16, 16)) {
						applyPreset(PRESETS[i]);
						Config.save();
						return true;
					}
				}
				for (int i = 0; i < 3; i++) {
					if (inside(mx, my, x + PADDING, sliderY(i) + 9, WIDTH - 2 * PADDING, 12)) {
						dragging = i;
						drag(mx);
						return true;
					}
				}
			}
			Config.save();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (dragging < 0) return false;
		drag(event.x());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging >= 0) {
			dragging = -1;
			Config.save();
		}

		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		int max = Math.max(0, Modules.ALL.size() * ROW - (listHeight() - HEADER - 12));
		scroll = Math.max(0, Math.min(max, scroll - (int) (vertical * 12)));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (FlexClientClient.openMenuKey.matches(event)) {
			onClose();
			return true;
		}

		if (event.key() == InputConstants.KEY_ESCAPE && selected != null) {
			back();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		Config.save();
	}

	private void back() {
		selected = null;
		dragging = -1;
	}

	private void drag(double mouseX) {
		float value = (float) ((mouseX - left() - PADDING - 2) / (WIDTH - 2 * PADDING - 4));
		value = Math.max(0, Math.min(1, value));

		if (dragging >= 3 && selected instanceof NpcAssist npc) {
			if (dragging == 3) npc.range = NpcAssist.MIN_RANGE + value * (NpcAssist.MAX_RANGE - NpcAssist.MIN_RANGE);
			else npc.chargeThreshold = NpcAssist.MIN_CHARGE + value * (NpcAssist.MAX_CHARGE - NpcAssist.MIN_CHARGE);
			return;
		}

		if (selected instanceof Hitbox hitbox && dragging == 8) {
			hitbox.size = Hitbox.MIN_SIZE + value * (Hitbox.MAX_SIZE - Hitbox.MIN_SIZE);
			return;
		}

		if (selected instanceof AimAssist aim) {
			if (dragging == 5) aim.range = AimAssist.MIN_RANGE + value * (AimAssist.MAX_RANGE - AimAssist.MIN_RANGE);
			else if (dragging == 6) aim.speed = AimAssist.MIN_SPEED + value * (AimAssist.MAX_SPEED - AimAssist.MIN_SPEED);
			else if (dragging == 7) aim.fov = AimAssist.MIN_FOV + value * (AimAssist.MAX_FOV - AimAssist.MIN_FOV);
			return;
		}

		Highlighter h = Modules.HIGHLIGHTER;
		switch (dragging) {
			case 0 -> h.hue = value;
			case 1 -> h.saturation = value;
			default -> h.brightness = value;
		}
	}

	private static void applyPreset(float[] preset) {
		Modules.HIGHLIGHTER.hue = preset[0];
		Modules.HIGHLIGHTER.saturation = preset[1];
		Modules.HIGHLIGHTER.brightness = preset[2];
	}

	private int swatchX(int index) {
		int gap = (WIDTH - 2 * PADDING - PRESETS.length * 16) / (PRESETS.length - 1);
		return left() + PADDING + index * (16 + gap);
	}

	private int sliderY(int index) {
		return top() + 64 + index * 25;
	}

	private static int argb(float hue, float saturation, float brightness) {
		return Color.HSBtoRGB(hue, saturation, brightness) | 0xFF000000;
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	/** A rectangle with softened 2px corners. */
	private static void rounded(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x + 2, y, x + w - 2, y + 1, color);
		graphics.fill(x + 1, y + 1, x + w - 1, y + 2, color);
		graphics.fill(x, y + 2, x + w, y + h - 2, color);
		graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
		graphics.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
	}
}
