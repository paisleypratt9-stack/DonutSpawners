package com.zaylon.donut.spawners;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SkriptVars {
	public record Var(String type, byte[] data) {}

	private SkriptVars() {}

	public static Map<String, Var> read(File csv) {
		Map<String, Var> out = new LinkedHashMap<>();
		if (!csv.isFile()) return out;
		try {
			for (String line : Files.readAllLines(csv.toPath(), StandardCharsets.UTF_8)) {
				if (line.isBlank() || line.startsWith("#")) continue;
				int a = line.lastIndexOf(", ");
				if (a < 0) continue;
				int b = line.lastIndexOf(", ", a - 1);
				if (b < 0) continue;
				String name = line.substring(0, b).trim();
				String type = line.substring(b + 2, a).trim();
				out.put(name, new Var(type, hex(line.substring(a + 2).trim())));
			}
		} catch (Exception e) {
		}
		return out;
	}

	private static byte[] hex(String s) {
		byte[] b = new byte[s.length() / 2];
		for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
		return b;
	}

	public static double number(Var v) {
		if (v == null) return Double.NaN;
		ByteBuffer bb = ByteBuffer.wrap(v.data());
		return switch (v.type()) {
			case "double" -> v.data().length >= 8 ? bb.getDouble() : Double.NaN;
			case "long" -> v.data().length >= 8 ? bb.getLong() : Double.NaN;
			case "integer" -> v.data().length >= 4 ? bb.getInt() : Double.NaN;
			case "float" -> v.data().length >= 4 ? bb.getFloat() : Double.NaN;
			default -> Double.NaN;
		};
	}

	public static String string(Var v) {
		if (v == null || !v.type().equals("string")) return null;
		return readStr(v.data(), 0);
	}

	private static String readStr(byte[] d, int i) {
		if (i + 1 >= d.length) return null;
		int len = d[i + 1] & 0xFF;
		if (i + 2 + len > d.length) return null;
		return new String(d, i + 2, len, StandardCharsets.UTF_8);
	}

	public static Object[] location(Var v) {
		if (v == null || !v.type().equals("location")) return null;
		byte[] d = v.data();
		int w = find(d, "\u0004name".getBytes(StandardCharsets.ISO_8859_1));
		if (w < 0) return null;
		String world = null;
		for (int i = w + 5; i < Math.min(d.length - 1, w + 12); i++) {
			if ((d[i] & 0xFF) == 0x80) {
				world = readStr(d, i);
				break;
			}
		}
		Double x = dbl(d, "\u0001x"), y = dbl(d, "\u0001y"), z = dbl(d, "\u0001z");
		if (world == null || x == null || y == null || z == null) return null;
		Float yaw = flt(d, "\u0003yaw"), pitch = flt(d, "\u0005pitch");
		return new Object[] {world, x, y, z, yaw == null ? 0f : yaw, pitch == null ? 0f : pitch};
	}

	private static Double dbl(byte[] d, String field) {
		int i = find(d, field.getBytes(StandardCharsets.ISO_8859_1));
		if (i < 0) return null;
		int at = i + field.length() + 1;
		return at + 8 <= d.length ? ByteBuffer.wrap(d, at, 8).getDouble() : null;
	}

	private static Float flt(byte[] d, String field) {
		int i = find(d, field.getBytes(StandardCharsets.ISO_8859_1));
		if (i < 0) return null;
		int at = i + field.length() + 1;
		return at + 4 <= d.length ? ByteBuffer.wrap(d, at, 4).getFloat() : null;
	}

	private static int find(byte[] d, byte[] p) {
		outer:
		for (int i = 0; i + p.length <= d.length; i++) {
			for (int j = 0; j < p.length; j++) if (d[i + j] != p[j]) continue outer;
			return i;
		}
		return -1;
	}
}
