package com.keilory.shadowmantle.bazaar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class BazaarPriceDatabase implements AutoCloseable {
    private static final int FILE_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DateTimeFormatter BACKUP_DATE_FORMAT = DateTimeFormatter.ofPattern("dd_MM_yyyy", Locale.ROOT);
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern STACK_COUNT_SUFFIX = Pattern.compile("(?i)\\s+x\\d+$");

    private final Path databasePath;
    private final Map<String, BazaarPrice> pricesByName = new HashMap<>();
    private final Map<String, BazaarPrice> pricesById = new HashMap<>();
    private boolean databaseFilePresent;

    private BazaarPriceDatabase(Path databasePath) {
        this.databasePath = databasePath;
    }

    public static BazaarPriceDatabase open(MinecraftClient client) throws SQLException {
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve("shadowmantle");
        try {
            Files.createDirectories(configDir);
            preserveLegacyDatabase(FabricLoader.getInstance().getConfigDir().resolve("bazaar_prices.db"));
            preserveLegacyDatabase(configDir.resolve("bazaar_prices.db"));
            BazaarPriceDatabase database = new BazaarPriceDatabase(configDir.resolve("bazaar_prices.json"));
            try {
                database.load();
            } catch (IOException invalidDatabase) {
                Path backup = uniqueSibling(database.databasePath, ".corrupt");
                moveFile(database.databasePath, backup);
                database.pricesById.clear();
                database.pricesByName.clear();
                database.databaseFilePresent = false;
                System.err.println("[ShadowMantle] Invalid Bazaar cache was preserved at "
                        + backup + "; starting with an empty cache.");
            }
            return database;
        } catch (IOException e) {
            throw new SQLException("Failed to initialize Bazaar JSON database", e);
        }
    }

    private static void preserveLegacyDatabase(Path path) throws IOException {
        for (Path candidate : List.of(
                path,
                path.resolveSibling(path.getFileName() + "-wal"),
                path.resolveSibling(path.getFileName() + "-shm"))) {
            if (Files.exists(candidate)) {
                moveFile(candidate, uniqueSibling(candidate, ".legacy-backup"));
            }
        }
    }

    private static Path uniqueSibling(Path source, String suffix) {
        Path candidate = source.resolveSibling(
                source.getFileName() + suffix + "-" + System.currentTimeMillis());
        int index = 2;
        while (Files.exists(candidate)) {
            candidate = source.resolveSibling(
                    source.getFileName() + suffix + "-" + System.currentTimeMillis() + "-" + index++);
        }
        return candidate;
    }

    private static void moveFile(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
            Files.move(source, target);
        }
    }

    private synchronized void load() throws IOException {
        pricesById.clear();
        pricesByName.clear();
        databaseFilePresent = Files.exists(databasePath);
        if (!databaseFilePresent) return;

        try (Reader reader = Files.newBufferedReader(databasePath)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray prices = root.getAsJsonArray("prices");
            if (prices == null) return;

            for (JsonElement element : prices) {
                if (!element.isJsonObject()) continue;
                JsonObject object = element.getAsJsonObject();
                String itemId = stringValue(object, "itemId");
                String itemName = stringValue(object, "itemName");
                if (itemId == null || itemName == null) continue;

                Double buyPrice = numberValue(object, "buyPrice");
                Double sellPrice = numberValue(object, "sellPrice");
                long updatedAt = object.has("updatedAt") ? object.get("updatedAt").getAsLong() : 0L;
                BazaarPriceSource source;
                try {
                    source = BazaarPriceSource.valueOf(stringValue(object, "source"));
                } catch (RuntimeException ignored) {
                    source = BazaarPriceSource.UNKNOWN;
                }

                put(new BazaarPrice(itemId, itemName, buyPrice, sellPrice, updatedAt, source));
            }
        } catch (RuntimeException e) {
            throw new IOException("Invalid Bazaar JSON database: " + databasePath, e);
        }
    }

    private static String stringValue(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    private static Double numberValue(JsonObject object, String key) {
        JsonElement value = object.get(key);
        if (value == null || value.isJsonNull()) return null;
        double number = value.getAsDouble();
        return Double.isFinite(number) ? number : null;
    }

    private void put(BazaarPrice price) {
        BazaarPrice previous = pricesById.put(price.itemId(), price);
        if (previous != null) {
            String previousName = normalize(previous.itemName());
            if (!previousName.isEmpty() && pricesByName.get(previousName) == previous) {
                pricesByName.remove(previousName);
            }
        }
        String normalizedName = normalize(price.itemName());
        if (!normalizedName.isEmpty()) pricesByName.put(normalizedName, price);
    }

    public synchronized void save(String itemId, String itemName, double buyPrice, double sellPrice) throws SQLException {
        saveBatch(List.of(new BazaarPrice(itemId, itemName, buyPrice, sellPrice,
                System.currentTimeMillis(), BazaarPriceSource.UNKNOWN)));
    }

    public synchronized void saveBatch(List<BazaarPrice> prices) throws SQLException {
        checkForExternalDeletion();
        if (prices.isEmpty()) return;
        try {
            for (BazaarPrice price : prices) {
                put(new BazaarPrice(price.itemId(), price.itemName(), price.buyPrice(), price.sellPrice(),
                        System.currentTimeMillis(), price.source()));
            }
            saveToDisk();
        } catch (IOException e) {
            throw new SQLException("Failed to save Bazaar prices", e);
        }
    }

    /**
     * Detects deletion of the active database while the game is running.
     * The in-memory data is backed up, then discarded before a fresh empty database is created.
     */
    public synchronized void checkForExternalDeletion() throws SQLException {
        if (!databaseFilePresent || Files.exists(databasePath)) return;

        try {
            Path backupPath = createBackupPath();
            writeToDisk(backupPath);
            pricesById.clear();
            pricesByName.clear();
            saveToDisk();
        } catch (IOException e) {
            throw new SQLException("Failed to back up deleted Bazaar database", e);
        }
    }

    private Path createBackupPath() {
        String date = LocalDate.now().format(BACKUP_DATE_FORMAT);
        String fileName = "backup_" + date + "_bazaar_prices.json";
        Path backupPath = databasePath.resolveSibling(fileName);
        int suffix = 2;
        while (Files.exists(backupPath)) {
            backupPath = databasePath.resolveSibling("backup_" + date + "_" + suffix + "_bazaar_prices.json");
            suffix++;
        }
        return backupPath;
    }

    private void saveToDisk() throws IOException {
        writeToDisk(databasePath);
        databaseFilePresent = true;
    }

    private void writeToDisk(Path targetPath) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("version", FILE_VERSION);
        JsonArray prices = new JsonArray();
        for (BazaarPrice price : pricesById.values()) {
            JsonObject object = new JsonObject();
            object.addProperty("itemId", price.itemId());
            object.addProperty("itemName", price.itemName());
            if (price.buyPrice() == null) object.add("buyPrice", null);
            else object.addProperty("buyPrice", price.buyPrice());
            if (price.sellPrice() == null) object.add("sellPrice", null);
            else object.addProperty("sellPrice", price.sellPrice());
            object.addProperty("updatedAt", price.updatedAt());
            object.addProperty("source", price.source().name());
            prices.add(object);
        }
        root.add("prices", prices);

        Path tempPath = targetPath.resolveSibling(targetPath.getFileName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(tempPath)) {
            GSON.toJson(root, writer);
        }
        try {
            Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicMoveError) {
            Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public synchronized BazaarPrice find(ItemStack stack) throws SQLException {
        checkForExternalDeletion();
        BazaarPrice byName = pricesByName.get(normalize(stack.getName().getString()));
        if (byName != null) return byName;
        String itemId = Registries.ITEM.getId(stack.getItem()).toString();
        return pricesById.get(itemId);
    }

    public synchronized BazaarPrice findByName(String itemName) throws SQLException {
        checkForExternalDeletion();
        String normalizedName = normalize(itemName);
        return normalizedName.isEmpty() ? null : pricesByName.get(normalizedName);
    }

    public synchronized BazaarPrice findDirectByName(String itemName) throws SQLException {
        BazaarPrice price = findByName(itemName);
        return price != null && price.isDirectBazaarPrice() ? price : null;
    }

    public static String normalize(String value) {
        String normalized = WHITESPACE.matcher(value.replace('\u00A0', ' ')).replaceAll(" ").trim();
        return STACK_COUNT_SUFFIX.matcher(normalized).replaceFirst("").trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public void close() {
        // JSON data is written atomically on every update.
    }
}
