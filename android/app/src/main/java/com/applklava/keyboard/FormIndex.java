package com.applklava.keyboard;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Compact sorted index of folded word forms.
 * A hit means the typed token is a known spelling and must not be rewritten.
 */
final class FormIndex {
    private final FormIndexPack pack;
    final int size;
    final boolean ready;

    private FormIndex(FormIndexPack pack, boolean ready) {
        this.pack = pack;
        this.size = pack.size;
        this.ready = ready;
    }

    static FormIndex missing() {
        return new FormIndex(FormIndexPack.empty(), false);
    }

    static FormIndex load(Context context, String asset, int minSize, String... sentinels) {
        String idxAsset = idxName(asset);
        FormIndex fromIdx = loadPacked(context, idxAsset, minSize, sentinels);
        if (fromIdx.ready) return fromIdx;
        return loadText(context, asset, minSize, sentinels);
    }

    private static FormIndex loadPacked(Context context, String asset, int minSize, String... sentinels) {
        InputStream in = null;
        try {
            in = open(context, asset);
            if (in == null) return missing();
            FormIndexPack pack = FormIndexPack.fromBytes(readAll(in));
            FormIndex index = validate(pack, asset, minSize, sentinels);
            if (index.ready) {
                WordDictionary.logInfo("Loaded " + index.size + " word forms from " + asset);
            }
            return index;
        } catch (Exception e) {
            WordDictionary.logError("Failed to load packed word-form asset " + asset, e);
            return missing();
        } finally {
            closeQuietly(in);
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
            FormIndexPack pack = FormIndexPack.fromUtf8(readAll(in));
            FormIndex index = validate(pack, asset, minSize, sentinels);
            if (index.ready) {
                WordDictionary.logInfo("Loaded " + index.size + " word forms from " + asset);
            }
            return index;
        } catch (Exception e) {
            WordDictionary.logError("Failed to load word-form asset " + asset, e);
            return missing();
        } finally {
            closeQuietly(in);
        }
    }

    private static FormIndex validate(FormIndexPack pack, String asset, int minSize, String... sentinels) {
        if (pack.size < minSize) {
            WordDictionary.logError("Word-form asset " + asset + " is too small: " + pack.size, null);
            return missing();
        }
        if (sentinels != null) {
            FormIndex probe = new FormIndex(pack, true);
            for (String sentinel : sentinels) {
                if (!probe.containsFolded(sentinel)) {
                    WordDictionary.logError("Word-form asset " + asset + " is missing " + sentinel, null);
                    return missing();
                }
            }
        }
        return new FormIndex(pack, pack.size > 0);
    }

    boolean containsFolded(String raw) {
        if (raw == null || size == 0) return false;
        String folded = WordDictionary.fold(raw.toLowerCase(java.util.Locale.ROOT).trim());
        if (folded.isEmpty()) return false;
        return pack.containsFolded(folded.getBytes(StandardCharsets.UTF_8));
    }

    private static String idxName(String asset) {
        if (asset != null && asset.endsWith(".txt")) {
            return asset.substring(0, asset.length() - 4) + ".idx";
        }
        return asset + ".idx";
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
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static void closeQuietly(InputStream in) {
        if (in == null) return;
        try { in.close(); } catch (Exception ignored) {}
    }
}
