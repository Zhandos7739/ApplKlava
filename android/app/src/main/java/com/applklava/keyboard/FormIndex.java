package com.applklava.keyboard;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Compact sorted index of folded word forms.
 * A hit means the typed token is a known spelling and must not be rewritten.
 */
final class FormIndex {
    private final byte[] data;
    private final int[] offsets;
    final int size;
    final boolean ready;

    private FormIndex(byte[] data, int[] offsets, int size, boolean ready) {
        this.data = data;
        this.offsets = offsets;
        this.size = size;
        this.ready = ready;
    }

    static FormIndex missing() {
        return new FormIndex(new byte[0], new int[]{0}, 0, false);
    }

    static FormIndex load(Context context, String asset, int minSize, String... sentinels) {
        String packedName = packedAssetName(asset);
        FormIndex packed = loadPacked(context, packedName, minSize, sentinels);
        if (packed.ready) return packed;
        return loadText(context, asset, minSize, sentinels);
    }

    private static String packedAssetName(String asset) {
        if (asset != null && asset.endsWith(".txt")) {
            return asset.substring(0, asset.length() - 4) + ".idx";
        }
        return asset + ".idx";
    }

    private static FormIndex loadPacked(Context context, String asset, int minSize, String... sentinels) {
        InputStream in = null;
        try {
            in = open(context, asset);
            if (in == null) return missing();
            byte[] raw = readAll(in);
            FormIndex index = fromPacked(raw);
            if (!index.ready || index.size < minSize) {
                WordDictionary.logError("Packed word-form asset " + asset + " is too small: " + index.size, null);
                return missing();
            }
            if (!hasSentinels(index, asset, sentinels)) return missing();
            WordDictionary.logInfo("Loaded " + index.size + " packed word forms from " + asset);
            return index;
        } catch (Exception e) {
            WordDictionary.logError("Failed to load packed word-form asset " + asset, e);
            return missing();
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static FormIndex loadText(Context context, String asset, int minSize, String... sentinels) {
        InputStream in = null;
        try {
            in = open(context, asset);
            if (in == null) {
                WordDictionary.logError("Missing word-form asset " + asset, null);
                return missing();
            }
            byte[] raw = readAll(in);
            FormIndex index = fromUtf8(raw);
            if (index.size < minSize) {
                WordDictionary.logError("Word-form asset " + asset + " is too small: " + index.size, null);
                return missing();
            }
            if (!hasSentinels(index, asset, sentinels)) return missing();
            WordDictionary.logInfo("Loaded " + index.size + " word forms from " + asset);
            return new FormIndex(index.data, index.offsets, index.size, true);
        } catch (Exception e) {
            WordDictionary.logError("Failed to load word-form asset " + asset, e);
            return missing();
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static boolean hasSentinels(FormIndex index, String asset, String... sentinels) {
        if (sentinels == null) return true;
        for (String sentinel : sentinels) {
            if (!index.containsFolded(sentinel)) {
                WordDictionary.logError("Word-form asset " + asset + " is missing " + sentinel, null);
                return false;
            }
        }
        return true;
    }

    /** KLFI v1: magic, version, count, dataLen, offsets[count+1], packed UTF-8 forms. */
    static FormIndex fromPacked(byte[] raw) {
        if (raw == null || raw.length < 16) return missing();
        if (raw[0] != 'K' || raw[1] != 'L' || raw[2] != 'F' || raw[3] != 'I') return missing();
        int version = readInt(raw, 4);
        int count = readInt(raw, 8);
        int dataLen = readInt(raw, 12);
        if (version != 1 || count <= 0 || dataLen < 0) return missing();
        int tableBytes = (count + 1) * 4;
        if (raw.length != 16 + tableBytes + dataLen) return missing();
        int[] offsets = new int[count + 1];
        int prev = 0;
        for (int i = 0; i <= count; i++) {
            int off = readInt(raw, 16 + i * 4);
            if (off < prev || off > dataLen) return missing();
            offsets[i] = off;
            prev = off;
        }
        if (offsets[count] != dataLen) return missing();
        byte[] data = new byte[dataLen];
        System.arraycopy(raw, 16 + tableBytes, data, 0, dataLen);
        return new FormIndex(data, offsets, count, true);
    }

    private static int readInt(byte[] raw, int at) {
        return (raw[at] & 0xff)
                | ((raw[at + 1] & 0xff) << 8)
                | ((raw[at + 2] & 0xff) << 16)
                | ((raw[at + 3] & 0xff) << 24);
    }

    boolean containsFolded(String raw) {
        if (raw == null || size == 0) return false;
        String folded = WordDictionary.fold(raw.toLowerCase(java.util.Locale.ROOT).trim());
        if (folded.isEmpty()) return false;
        byte[] query = folded.getBytes(StandardCharsets.UTF_8);
        int lo = 0;
        int hi = size - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int cmp = compare(mid, query);
            if (cmp < 0) lo = mid + 1;
            else if (cmp > 0) hi = mid - 1;
            else return true;
        }
        return false;
    }

    private int compare(int index, byte[] query) {
        int start = offsets[index];
        int end = offsets[index + 1];
        int n = Math.min(end - start, query.length);
        for (int i = 0; i < n; i++) {
            int a = data[start + i] & 0xff;
            int b = query[i] & 0xff;
            if (a != b) return a - b;
        }
        return (end - start) - query.length;
    }

    private static InputStream open(Context context, String asset) throws Exception {
        if (context != null) {
            AssetManager assets = context.getAssets();
            return assets.open(asset);
        }
        return WordDictionary.class.getResourceAsStream("/" + asset);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    /** Parse, fold ё→е, sort, and unique. UTF-8 byte order matches Unicode order. */
    static FormIndex fromUtf8(byte[] raw) {
        int lines = 1;
        for (byte b : raw) if (b == '\n') lines++;
        int[] starts = new int[lines];
        int[] ends = new int[lines];
        int count = 0;
        int lineStart = 0;
        for (int i = 0; i <= raw.length; i++) {
            if (i == raw.length || raw[i] == '\n') {
                int end = i;
                if (end > lineStart && raw[end - 1] == '\r') end--;
                while (lineStart < end && (raw[lineStart] == ' ' || raw[lineStart] == '\t')) lineStart++;
                while (end > lineStart && (raw[end - 1] == ' ' || raw[end - 1] == '\t')) end--;
                if (end > lineStart) {
                    starts[count] = lineStart;
                    ends[count] = end;
                    count++;
                }
                lineStart = i + 1;
            }
        }
        byte[] folded = new byte[raw.length];
        int[] fStart = new int[count];
        int[] fEnd = new int[count];
        int pos = 0;
        for (int i = 0; i < count; i++) {
            fStart[i] = pos;
            pos = foldCopy(raw, starts[i], ends[i], folded, pos);
            fEnd[i] = pos;
        }
        Integer[] order = new Integer[count];
        for (int i = 0; i < count; i++) order[i] = i;
        final byte[] blob = folded;
        final int[] fs = fStart;
        final int[] fe = fEnd;
        Arrays.sort(order, (a, b) -> compareSlice(blob, fs[a], fe[a], fs[b], fe[b]));

        ByteArrayOutputStream packed = new ByteArrayOutputStream(pos);
        int[] offsets = new int[count + 1];
        int unique = 0;
        int prev = -1;
        for (int idx : order) {
            if (prev >= 0 && compareSlice(blob, fs[prev], fe[prev], fs[idx], fe[idx]) == 0) continue;
            offsets[unique] = packed.size();
            packed.write(blob, fs[idx], fe[idx] - fs[idx]);
            unique++;
            prev = idx;
        }
        offsets[unique] = packed.size();
        return new FormIndex(packed.toByteArray(), Arrays.copyOf(offsets, unique + 1), unique, unique > 0);
    }

    private static int foldCopy(byte[] src, int start, int end, byte[] dst, int pos) {
        for (int i = start; i < end; ) {
            int b = src[i] & 0xff;
            // UTF-8 ё is D1 91, Ё is D0 81. Fold both to е (D0 B5). Also ASCII uppercase.
            if (b == 0xD1 && i + 1 < end && (src[i + 1] & 0xff) == 0x91) {
                dst[pos++] = (byte) 0xD0;
                dst[pos++] = (byte) 0xB5;
                i += 2;
            } else if (b == 0xD0 && i + 1 < end && (src[i + 1] & 0xff) == 0x81) {
                dst[pos++] = (byte) 0xD0;
                dst[pos++] = (byte) 0xB5;
                i += 2;
            } else if (b >= 'A' && b <= 'Z') {
                dst[pos++] = (byte) (b + 32);
                i++;
            } else if (b == 0xD0 && i + 1 < end) {
                int b2 = src[i + 1] & 0xff;
                // Cyrillic А-Я in UTF-8 is D0 90 .. D0 AF; lowercase is +0x20.
                if (b2 >= 0x90 && b2 <= 0x9F) {
                    dst[pos++] = (byte) 0xD0;
                    dst[pos++] = (byte) (b2 + 0x20);
                    i += 2;
                } else if (b2 >= 0xA0 && b2 <= 0xAF) {
                    dst[pos++] = (byte) 0xD1;
                    dst[pos++] = (byte) (b2 - 0x20);
                    i += 2;
                } else {
                    dst[pos++] = src[i++];
                }
            } else {
                dst[pos++] = src[i++];
            }
        }
        return pos;
    }

    private static int compareSlice(byte[] data, int a0, int a1, int b0, int b1) {
        int n = Math.min(a1 - a0, b1 - b0);
        for (int i = 0; i < n; i++) {
            int a = data[a0 + i] & 0xff;
            int b = data[b0 + i] & 0xff;
            if (a != b) return a - b;
        }
        return (a1 - a0) - (b1 - b0);
    }
}
