package dev.requiemfps;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class RequiemFPSClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        RequiemConfig.load();
        OcclusionCuller.register();
    }

    static final class RequiemConfig {
        static volatile boolean entityOcclusion = true;
        static volatile boolean blockEntityOcclusion = true;
        static volatile double maxEntityDistance = 72.0;
        static volatile double maxBlockEntityDistance = 48.0;
        static volatile double minOcclusionDistance = 6.0;
        static volatile int checksPerTick = 6;
        static volatile int visibleRefreshTicks = 12;
        static volatile int hiddenRefreshTicks = 2;

        private RequiemConfig() { }

        static void load() {
            Path file = FabricLoader.getInstance().getConfigDir().resolve("requiemfps.properties");
            Properties p = new Properties();
            p.setProperty("entityOcclusion", "true");
            p.setProperty("blockEntityOcclusion", "true");
            p.setProperty("maxEntityDistance", "72");
            p.setProperty("maxBlockEntityDistance", "48");
            p.setProperty("minOcclusionDistance", "6");
            p.setProperty("checksPerTick", "6");
            p.setProperty("visibleRefreshTicks", "12");
            p.setProperty("hiddenRefreshTicks", "2");

            try {
                Files.createDirectories(file.getParent());
                if (Files.exists(file)) {
                    try (InputStream in = Files.newInputStream(file)) {
                        p.load(in);
                    }
                } else {
                    try (OutputStream out = Files.newOutputStream(file)) {
                        p.store(out, "RequiemFPS Advanced - client-side rendering optimizations");
                    }
                }
                entityOcclusion = Boolean.parseBoolean(p.getProperty("entityOcclusion", "true"));
                blockEntityOcclusion = Boolean.parseBoolean(p.getProperty("blockEntityOcclusion", "true"));
                maxEntityDistance = clampDistance(p.getProperty("maxEntityDistance"), 72.0);
                maxBlockEntityDistance = clampDistance(p.getProperty("maxBlockEntityDistance"), 48.0);
                minOcclusionDistance = Math.max(0.0, Math.min(32.0,
                        Double.parseDouble(p.getProperty("minOcclusionDistance", "6"))));
                checksPerTick = Math.max(1, Math.min(32,
                        Integer.parseInt(p.getProperty("checksPerTick", "6"))));
                visibleRefreshTicks = Math.max(2, Math.min(200,
                        Integer.parseInt(p.getProperty("visibleRefreshTicks", "12"))));
                hiddenRefreshTicks = Math.max(1, Math.min(20,
                        Integer.parseInt(p.getProperty("hiddenRefreshTicks", "2"))));
            } catch (Exception ex) {
                System.err.println("[RequiemFPS] Could not read config; safe defaults are active: " + ex.getMessage());
            }
        }

        private static double clampDistance(String value, double fallback) {
            try {
                double d = Double.parseDouble(value.trim());
                if (d <= 0.0) return 0.0;
                return Math.max(16.0, Math.min(256.0, d));
            } catch (RuntimeException ex) {
                return fallback;
            }
        }
    }
}
