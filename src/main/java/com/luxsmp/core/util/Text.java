package com.luxsmp.core.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/** Small helpers so every screen uses the same visual language. */
public final class Text {
	public static final String PREFIX = "§8[§6Lux§8] §r";

	private Text() {
	}

	public static MutableComponent gold(String value) {
		return Component.literal(value).withStyle(ChatFormatting.GOLD);
	}

	public static MutableComponent gray(String value) {
		return Component.literal(value).withStyle(ChatFormatting.GRAY);
	}

	public static MutableComponent white(String value) {
		return Component.literal(value).withStyle(ChatFormatting.WHITE);
	}

	public static MutableComponent green(String value) {
		return Component.literal(value).withStyle(ChatFormatting.GREEN);
	}

	public static MutableComponent red(String value) {
		return Component.literal(value).withStyle(ChatFormatting.RED);
	}

	public static MutableComponent yellow(String value) {
		return Component.literal(value).withStyle(ChatFormatting.YELLOW);
	}

	public static MutableComponent aqua(String value) {
		return Component.literal(value).withStyle(ChatFormatting.AQUA);
	}

	public static MutableComponent darkGray(String value) {
		return Component.literal(value).withStyle(ChatFormatting.DARK_GRAY);
	}

	/** Literal with legacy '&amp;' colour codes translated. */
	public static MutableComponent legacy(String value) {
		return Component.literal(legacyToSection(value));
	}

	public static String legacyToSection(String value) {
		char[] chars = value.toCharArray();
		for (int i = 0; i < chars.length - 1; i++) {
			if (chars[i] == '&' && "0123456789abcdefklmnor".indexOf(Character.toLowerCase(chars[i + 1])) >= 0) {
				chars[i] = '§';
			}
		}
		return new String(chars);
	}

	public static MutableComponent named(Component name, ChatFormatting... formats) {
		return name.copy().withStyle(Style.EMPTY.applyFormats(formats));
	}

	public static List<Component> lines(String... values) {
		List<Component> out = new ArrayList<>(values.length);
		for (String value : values) {
			out.add(Component.literal(value).withStyle(ChatFormatting.GRAY));
		}
		return out;
	}

	public static String formatDuration(long millis) {
		if (millis <= 0) {
			return "0s";
		}
		long totalSeconds = millis / 1000L;
		long days = totalSeconds / 86400L;
		long hours = (totalSeconds % 86400L) / 3600L;
		long minutes = (totalSeconds % 3600L) / 60L;
		long seconds = totalSeconds % 60L;
		StringBuilder builder = new StringBuilder();
		if (days > 0) {
			builder.append(days).append("d ");
		}
		if (hours > 0) {
			builder.append(hours).append("h ");
		}
		if (minutes > 0) {
			builder.append(minutes).append("m ");
		}
		if (seconds > 0 || builder.isEmpty()) {
			builder.append(seconds).append("s");
		}
		return builder.toString().trim();
	}

	public static String formatNumber(long value) {
		return String.format("%,d", value);
	}

	public static String percent(double fraction) {
		double pct = fraction * 100.0;
		if (pct >= 10) {
			return String.format("%.1f%%", pct);
		}
		if (pct >= 1) {
			return String.format("%.2f%%", pct);
		}
		return String.format("%.3f%%", pct);
	}
}
