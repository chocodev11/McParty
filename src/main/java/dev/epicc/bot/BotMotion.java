package dev.epicc.bot;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Camera and key habits of real players, measured from recordings by {@code tools/bot_motion.py} into
 * {@code bot-motion.txt}. A value is a single number or a list of quantiles that {@link #sample} draws from.
 */
public final class BotMotion {

    private final Map<String, double[]> table;

    private BotMotion(Map<String, double[]> table) {
        this.table = table;
    }

    public static BotMotion load(InputStream in) throws IOException {
        Map<String, double[]> table = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int equals = line.indexOf('=');
                if (line.startsWith("#") || equals < 0) {
                    continue;
                }
                table.put(line.substring(0, equals), Arrays.stream(line.substring(equals + 1).trim().split(" "))
                        .mapToDouble(Double::parseDouble).toArray());
            }
        }
        return new BotMotion(table);
    }

    public double value(String key) {
        return values(key)[0];
    }

    /** A draw from the measured distribution, linear between neighbouring quantiles. */
    public double sample(String key, RandomGenerator random) {
        double[] quantiles = values(key);
        double at = random.nextDouble() * (quantiles.length - 1);
        int below = (int) at;
        if (below == quantiles.length - 1) {
            return quantiles[below];
        }
        return quantiles[below] + (quantiles[below + 1] - quantiles[below]) * (at - below);
    }

    private double[] values(String key) {
        double[] values = table.get(key);
        if (values == null) {
            throw new IllegalArgumentException("bot-motion.txt has no " + key);
        }
        return values;
    }
}
