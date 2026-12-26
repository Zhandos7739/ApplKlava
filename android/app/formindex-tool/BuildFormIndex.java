package com.applklava.keyboard;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Build-time writer for ready FormIndex blobs.
 * Usage: BuildFormIndex in.txt out.idx minSize [sentinel...]
 */
public final class BuildFormIndex {
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.err.println("Usage: BuildFormIndex in.txt out.idx minSize [sentinel...]");
            System.exit(2);
        }
        Path in = Paths.get(args[0]);
        Path out = Paths.get(args[1]);
        int minSize = Integer.parseInt(args[2]);
        long t0 = System.nanoTime();
        byte[] raw = Files.readAllBytes(in);
        FormIndexPack pack = FormIndexPack.fromUtf8(raw);
        if (pack.size < minSize) {
            throw new IllegalStateException(in + " produced only " + pack.size + " forms, need " + minSize);
        }
        for (int i = 3; i < args.length; i++) {
            String sentinel = args[i];
            byte[] folded = foldQuery(sentinel);
            if (!pack.containsFolded(folded)) {
                throw new IllegalStateException(in + " is missing sentinel " + sentinel);
            }
        }
        Path parent = out.getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.write(out, pack.toBytes());
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        System.out.println("Wrote " + pack.size + " forms to " + out + " in " + ms + " ms");
    }

    private static byte[] foldQuery(String raw) {
        byte[] src = raw.toLowerCase(java.util.Locale.ROOT).trim()
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] dst = new byte[src.length];
        int n = FormIndexPack.foldCopy(src, 0, src.length, dst, 0);
        return java.util.Arrays.copyOf(dst, n);
    }
}
