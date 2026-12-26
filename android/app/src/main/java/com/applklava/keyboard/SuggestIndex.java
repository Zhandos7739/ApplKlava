package com.applklava.keyboard;

import java.util.Arrays;

/**
 * Folded prefix order plus a hashed deletion table over the frequency lexicon.
 * Completions are a contiguous range. Typo candidates share a deletion with the
 * typed token, so a key tap does not scan 40k words or build 200k edit strings.
 */
final class SuggestIndex {
    private static final long HASH_MASK = 0xFFFFFFFFFFFFL;
    final String[] words;
    final String[] folded;
    final int[] byFold;
    private final long[] deletes;

    private SuggestIndex(String[] words, String[] folded, int[] byFold, long[] deletes) {
        this.words = words;
        this.folded = folded;
        this.byFold = byFold;
        this.deletes = deletes;
    }

    static SuggestIndex build(String[] words) {
        int n = words.length;
        if (n > 0xFFFF) {
            throw new IllegalStateException("lexicon too large for packed ids: " + n);
        }
        String[] folded = new String[n];
        Integer[] order = new Integer[n];
        int maxLen = 1;
        for (int i = 0; i < n; i++) {
            folded[i] = WordDictionary.fold(words[i]);
            order[i] = i;
            if (folded[i].length() > maxLen) maxLen = folded[i].length();
        }
        Arrays.sort(order, (a, b) -> {
            int cmp = folded[a].compareTo(folded[b]);
            return cmp != 0 ? cmp : Integer.compare(a, b);
        });
        int[] byFold = new int[n];
        for (int i = 0; i < n; i++) byFold[i] = order[i];

        int cap = Math.max(16, n * 48);
        long[] packed = new long[cap];
        int size = 0;
        char[] buf1 = new char[maxLen];
        char[] buf2 = new char[maxLen];
        for (int id = 0; id < n; id++) {
            String w = folded[id];
            int len = w.length();
            packed[size++] = pack(hash(w), id);
            for (int a = 0; a < len; a++) {
                int m = 0;
                for (int k = 0; k < len; k++) {
                    if (k != a) buf1[m++] = w.charAt(k);
                }
                if (size + 2 >= packed.length) packed = Arrays.copyOf(packed, packed.length * 2);
                packed[size++] = pack(hash(buf1, m), id);
                for (int b = a; b < m; b++) {
                    int p = 0;
                    for (int k = 0; k < m; k++) {
                        if (k != b) buf2[p++] = buf1[k];
                    }
                    if (size + 2 >= packed.length) packed = Arrays.copyOf(packed, packed.length * 2);
                    packed[size++] = pack(hash(buf2, p), id);
                }
            }
        }
        packed = Arrays.copyOf(packed, size);
        // Arrays.sort is signed; flip the sign bit so packed hashes sort unsigned.
        for (int i = 0; i < packed.length; i++) packed[i] ^= Long.MIN_VALUE;
        Arrays.sort(packed);
        for (int i = 0; i < packed.length; i++) packed[i] ^= Long.MIN_VALUE;
        return new SuggestIndex(words, folded, byFold, packed);
    }

    void markPrefix(String foldedPrefix, boolean[] marked) {
        if (foldedPrefix == null || foldedPrefix.isEmpty() || words.length == 0) return;
        int lo = lowerBound(foldedPrefix);
        for (int i = lo; i < byFold.length; i++) {
            int idx = byFold[i];
            if (!folded[idx].startsWith(foldedPrefix)) break;
            marked[idx] = true;
        }
    }

    void markTypoCandidates(String foldedTyped, boolean[] marked) {
        if (foldedTyped == null || foldedTyped.isEmpty()) return;
        markHash(hash(foldedTyped), marked);
        int maxDist = foldedTyped.length() >= 4 ? 2 : 1;
        int n = foldedTyped.length();
        char[] buf1 = new char[n];
        char[] buf2 = new char[Math.max(0, n - 1)];
        for (int a = 0; a < n; a++) {
            int m = 0;
            for (int k = 0; k < n; k++) {
                if (k != a) buf1[m++] = foldedTyped.charAt(k);
            }
            markHash(hash(buf1, m), marked);
            markExactDeleted(buf1, m, marked);
            if (maxDist < 2) continue;
            for (int b = a; b < m; b++) {
                int p = 0;
                for (int k = 0; k < m; k++) {
                    if (k != b) buf2[p++] = buf1[k];
                }
                markHash(hash(buf2, p), marked);
                markExactDeleted(buf2, p, marked);
            }
        }
    }

    private void markExactDeleted(char[] buf, int len, boolean[] marked) {
        if (len <= 0) return;
        String key = new String(buf, 0, len);
        int lo = lowerBound(key);
        for (int i = lo; i < byFold.length; i++) {
            int idx = byFold[i];
            if (!folded[idx].equals(key)) break;
            marked[idx] = true;
        }
    }

    private void markHash(long hash, boolean[] marked) {
        long key = hash & HASH_MASK;
        int lo = 0;
        int hi = deletes.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            long midHash = deletes[mid] >>> 16;
            if (Long.compareUnsigned(midHash, key) < 0) lo = mid + 1;
            else hi = mid;
        }
        for (int i = lo; i < deletes.length; i++) {
            long packed = deletes[i];
            if ((packed >>> 16) != key) break;
            marked[(int) (packed & 0xFFFF)] = true;
        }
    }

    private int lowerBound(String foldedPrefix) {
        int lo = 0;
        int hi = byFold.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (folded[byFold[mid]].compareTo(foldedPrefix) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    private static long pack(long hash, int id) {
        return ((hash & HASH_MASK) << 16) | (id & 0xFFFF);
    }

    static long hash(String s) {
        long h = 1125899906842597L;
        for (int i = 0; i < s.length(); i++) h = 31L * h + s.charAt(i);
        return h;
    }

    static long hash(char[] buf, int len) {
        long h = 1125899906842597L;
        for (int i = 0; i < len; i++) h = 31L * h + buf[i];
        return h;
    }
}
