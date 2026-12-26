package com.applklava.keyboard;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * Folded, sorted, unique word-form blob. Built from newline-separated UTF-8
 * text, or restored from a prebuilt {@code .idx} without parsing or sorting.
 */
final class FormIndexPack {
    static final byte[] MAGIC = {'K', 'F', 'R', 'M'};
    static final int VERSION = 1;

    final byte[] data;
    final int[] offsets;
    final int size;

    FormIndexPack(byte[] data, int[] offsets, int size) {
        this.data = data;
        this.offsets = offsets;
        this.size = size;
    }

    static FormIndexPack empty() {
        return new FormIndexPack(new byte[0], new int[]{0}, 0);
    }

    /** Parse, fold ё→е, sort, and unique. UTF-8 byte order matches Unicode order. */
    static FormIndexPack fromUtf8(byte[] raw) {
        if (raw == null || raw.length == 0) return empty();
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
        return new FormIndexPack(packed.toByteArray(), Arrays.copyOf(offsets, unique + 1), unique);
    }

    byte[] toBytes() {
        int header = MAGIC.length + 4 + 4 + 4;
        ByteBuffer buf = ByteBuffer.allocate(header + (size + 1) * 4 + data.length);
        buf.order(ByteOrder.BIG_ENDIAN);
        buf.put(MAGIC);
        buf.putInt(VERSION);
        buf.putInt(size);
        buf.putInt(data.length);
        for (int i = 0; i <= size; i++) buf.putInt(offsets[i]);
        buf.put(data, 0, data.length);
        return buf.array();
    }

    static FormIndexPack fromBytes(byte[] raw) {
        if (raw == null || raw.length < MAGIC.length + 12) {
            throw new IllegalArgumentException("form index too short");
        }
        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.BIG_ENDIAN);
        for (byte expect : MAGIC) {
            if (buf.get() != expect) throw new IllegalArgumentException("bad form index magic");
        }
        int version = buf.getInt();
        if (version != VERSION) throw new IllegalArgumentException("unsupported form index version " + version);
        int size = buf.getInt();
        int dataLen = buf.getInt();
        if (size < 0 || dataLen < 0) throw new IllegalArgumentException("negative form index size");
        long need = (long) MAGIC.length + 12 + (long) (size + 1) * 4 + dataLen;
        if (raw.length < need) throw new IllegalArgumentException("truncated form index");
        int[] offsets = new int[size + 1];
        for (int i = 0; i <= size; i++) offsets[i] = buf.getInt();
        if (offsets[0] != 0 || offsets[size] != dataLen) {
            throw new IllegalArgumentException("form index offsets do not cover data");
        }
        for (int i = 1; i <= size; i++) {
            if (offsets[i] < offsets[i - 1] || offsets[i] > dataLen) {
                throw new IllegalArgumentException("form index offsets are not monotonic");
            }
        }
        byte[] data = new byte[dataLen];
        buf.get(data);
        FormIndexPack pack = new FormIndexPack(data, offsets, size);
        if (!pack.isSortedUnique()) {
            throw new IllegalArgumentException("form index is not sorted unique");
        }
        return pack;
    }

    boolean containsFolded(byte[] query) {
        if (query == null || query.length == 0 || size == 0) return false;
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

    int compare(int index, byte[] query) {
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

    private boolean isSortedUnique() {
        for (int i = 1; i < size; i++) {
            if (compareSlice(data, offsets[i - 1], offsets[i], offsets[i], offsets[i + 1]) >= 0) {
                return false;
            }
        }
        return true;
    }

    static int foldCopy(byte[] src, int start, int end, byte[] dst, int pos) {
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

    static int compareSlice(byte[] data, int a0, int a1, int b0, int b1) {
        int n = Math.min(a1 - a0, b1 - b0);
        for (int i = 0; i < n; i++) {
            int a = data[a0 + i] & 0xff;
            int b = data[b0 + i] & 0xff;
            if (a != b) return a - b;
        }
        return (a1 - a0) - (b1 - b0);
    }
}
