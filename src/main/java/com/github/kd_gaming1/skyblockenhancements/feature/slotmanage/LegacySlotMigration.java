package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/**
 * One-time migration from 1.x flat slot-lock storage ({@code slot_locks.json} and
 * {@code profile_id_cache.json}) into the 2.0 per-profile directory layout.
 *
 * <p>Existing 2.0 files are never overwritten. Successfully migrated legacy files are renamed to
 * {@code *.migrated} so migration only runs once.
 */
public final class LegacySlotMigration {

    private static final String LEGACY_SLOTS_FILE = "slot_locks.json";
    private static final String LEGACY_PROFILE_CACHE = "profile_id_cache.json";
    private static final String DEFAULT_PROFILE = "default";

    private LegacySlotMigration() {}

    /** Migrates any 1.x slot-lock and profile-cache files found under {@code modConfigDir}. */
    public static void migrateIfNeeded(Path modConfigDir) {
        migrateSlotLocks(modConfigDir);
        migrateProfileCache(modConfigDir);
    }

    private static void migrateSlotLocks(Path modConfigDir) {
        Path legacyFile = modConfigDir.resolve(LEGACY_SLOTS_FILE);
        if (!Files.exists(legacyFile)) {
            return;
        }

        JsonObject root;
        try (BufferedReader reader = Files.newBufferedReader(legacyFile, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) {
                throw new IllegalStateException("Expected JSON object");
            }
            root = parsed.getAsJsonObject();
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("Could not read legacy {}; quarantining", legacyFile, e);
            AtomicFiles.quarantine(legacyFile);
            return;
        }

        int migratedBuckets = 0;
        boolean hadWriteFailure = false;
        if (root.has("buckets") && root.get("buckets").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("buckets").entrySet()) {
                BucketResult result = migrateBucket(modConfigDir, entry.getKey(), entry.getValue());
                if (result == BucketResult.MIGRATED) {
                    migratedBuckets++;
                } else if (result == BucketResult.WRITE_FAILED) {
                    hadWriteFailure = true;
                }
            }
        }

        if (!hadWriteFailure) {
            markMigrated(legacyFile);
        } else {
            SkyblockEnhancements.LOGGER.warn(
                    "Leaving legacy {} unrenamed due to write failure(s)", legacyFile);
        }
        if (migratedBuckets > 0) {
            SkyblockEnhancements.LOGGER.info(
                    "Migrated {} legacy slot-lock profile bucket(s) to 2.0 layout", migratedBuckets);
        }
    }

    private enum BucketResult {
        SKIPPED,
        MIGRATED,
        WRITE_FAILED
    }

    private static BucketResult migrateBucket(Path modConfigDir, String bucketKey, JsonElement value) {
        if (bucketKey == null || bucketKey.isBlank() || value == null) {
            return BucketResult.SKIPPED;
        }
        int sep = bucketKey.indexOf('|');
        String account = (sep >= 0) ? bucketKey.substring(0, sep) : bucketKey;
        String profile = (sep >= 0 && sep + 1 < bucketKey.length())
                ? bucketKey.substring(sep + 1)
                : DEFAULT_PROFILE;
        if (!AtomicFiles.isSafePathSegment(account) || !AtomicFiles.isSafePathSegment(profile)) {
            SkyblockEnhancements.LOGGER.warn("Skipping legacy bucket with unsafe key: {}", bucketKey);
            return BucketResult.SKIPPED;
        }

        Path profilesRoot = modConfigDir.resolve("profiles").normalize();
        Path target = profilesRoot
                .resolve(account)
                .resolve(profile)
                .resolve(LEGACY_SLOTS_FILE)
                .normalize();
        if (!target.startsWith(profilesRoot)) {
            return BucketResult.SKIPPED;
        }
        if (Files.exists(target)) {
            return BucketResult.SKIPPED;
        }

        JsonObject out = buildV1Payload(value);
        if (out == null) {
            return BucketResult.SKIPPED;
        }

        try {
            AtomicFiles.writeJson(target, out);
            return BucketResult.MIGRATED;
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.error("Failed to write migrated slot locks to {}", target, e);
            return BucketResult.WRITE_FAILED;
        }
    }

    private static JsonObject buildV1Payload(JsonElement value) {
        JsonArray locked = new JsonArray();
        JsonObject binds = new JsonObject();

        if (value.isJsonArray()) {
            // Earliest 1.x format: bare array of locked slot indices.
            for (JsonElement el : value.getAsJsonArray()) {
                if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                    locked.add(el.getAsInt());
                }
            }
        } else if (value.isJsonObject()) {
            JsonObject obj = value.getAsJsonObject();
            if (obj.has("locked") && obj.get("locked").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("locked")) {
                    if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                        locked.add(el.getAsInt());
                    }
                }
            }
            if (obj.has("binds") && obj.get("binds").isJsonObject()) {
                for (Map.Entry<String, JsonElement> bind : obj.getAsJsonObject("binds").entrySet()) {
                    JsonElement val = bind.getValue();
                    if (val == null || !val.isJsonPrimitive() || !val.getAsJsonPrimitive().isNumber()) {
                        continue;
                    }
                    try {
                        int source = Integer.parseInt(bind.getKey());
                        int target = val.getAsInt();
                        if (target >= 0 && target <= 8 && source >= 9 && source <= 40) {
                            binds.addProperty(String.valueOf(source), target);
                        }
                    } catch (NumberFormatException ignored) {
                        // Skip malformed bind entry.
                    }
                }
            }
        } else {
            return null;
        }

        if (locked.isEmpty() && binds.isEmpty()) {
            return null;
        }

        JsonObject out = new JsonObject();
        out.addProperty("version", 1);
        out.add("locked", locked);
        out.add("binds", binds);
        return out;
    }

    private static void migrateProfileCache(Path modConfigDir) {
        Path legacyCache = modConfigDir.resolve(LEGACY_PROFILE_CACHE);
        if (!Files.exists(legacyCache)) {
            return;
        }

        JsonObject root;
        try (BufferedReader reader = Files.newBufferedReader(legacyCache, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) {
                throw new IllegalStateException("Expected JSON object");
            }
            root = parsed.getAsJsonObject();
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("Could not read legacy {}; quarantining", legacyCache, e);
            AtomicFiles.quarantine(legacyCache);
            return;
        }

        Path accountsRoot = modConfigDir.resolve("accounts").normalize();
        boolean hadWriteFailure = false;
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String account = entry.getKey();
            if (!AtomicFiles.isSafePathSegment(account) || !entry.getValue().isJsonPrimitive()) {
                continue;
            }
            String profile = entry.getValue().getAsString().strip();
            if (!AtomicFiles.isSafePathSegment(profile)) {
                continue;
            }
            Path pointer = accountsRoot
                    .resolve(account)
                    .resolve("last_profile.txt")
                    .normalize();
            if (!pointer.startsWith(accountsRoot) || Files.exists(pointer)) {
                continue;
            }
            try {
                AtomicFiles.writeString(pointer, profile);
            } catch (IOException e) {
                hadWriteFailure = true;
                SkyblockEnhancements.LOGGER.error("Failed to migrate profile pointer for {}", account, e);
            }
        }

        if (!hadWriteFailure) {
            markMigrated(legacyCache);
        } else {
            SkyblockEnhancements.LOGGER.warn(
                    "Leaving legacy {} unrenamed due to write failure(s)", legacyCache);
        }
    }

    private static void markMigrated(Path file) {
        Path migrated = file.resolveSibling(file.getFileName() + ".migrated");
        try {
            Files.move(file, migrated, REPLACE_EXISTING);
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.warn("Could not rename migrated file {}", file, e);
        }
    }
}
