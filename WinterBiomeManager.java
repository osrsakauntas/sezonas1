package lt.kodari.metulaikai;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.persistence.PersistentDataType;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class WinterBiomeManager implements Listener {
    private final MetuLaikuPlugin plugin;
    private final SeasonManager seasons;
    private final NamespacedKey originalBiomesKey;
    private final Set<Chunk> pendingChunks = new LinkedHashSet<>();

    public WinterBiomeManager(MetuLaikuPlugin plugin, SeasonManager seasons) {
        this.plugin = plugin;
        this.seasons = seasons;
        this.originalBiomesKey = new NamespacedKey(plugin, "winter-original-biomes");
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::processNextChunk, 1L, 1L);
        refreshSeason();
    }

    public void refreshSeason() {
        pendingChunks.clear();
        for (World world : Bukkit.getWorlds()) {
            pendingChunks.addAll(Arrays.asList(world.getLoadedChunks()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        pendingChunks.add(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChunkUnload(ChunkUnloadEvent event) {
        pendingChunks.remove(event.getChunk());
    }

    private void processNextChunk() {
        Iterator<Chunk> iterator = pendingChunks.iterator();
        if (!iterator.hasNext()) {
            return;
        }
        Chunk chunk = iterator.next();
        iterator.remove();
        World world = chunk.getWorld();
        if (!world.isChunkLoaded(chunk.getX(), chunk.getZ())) {
            return;
        }
        byte[] original = chunk.getPersistentDataContainer()
                .get(originalBiomesKey, PersistentDataType.BYTE_ARRAY);
        boolean winter = seasons.getSeason() == Season.WINTER && seasons.isManagedWorld(world);
        if (!winter && original == null) {
            return;
        }
        try {
            boolean changed;
            if (winter) {
                Biome snowy = Registry.BIOME.get(NamespacedKey.minecraft("snowy_plains"));
                if (snowy == null) {
                    throw new IOException("Nerastas minecraft:snowy_plains biomas");
                }
                if (original == null) {
                    // The backup and biome edits are saved together in the chunk itself.
                    chunk.getPersistentDataContainer().set(originalBiomesKey,
                            PersistentDataType.BYTE_ARRAY, captureBiomes(chunk));
                }
                changed = applyBiomes(chunk, null, snowy);
            } else {
                Biome[] biomes = readBiomes(world, original);
                changed = applyBiomes(chunk, biomes, null);
                chunk.getPersistentDataContainer().remove(originalBiomesKey);
            }
            if (changed) {
                world.refreshChunk(chunk.getX(), chunk.getZ());
            }
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().severe("Nepavyko pakeisti arba atkurti biomų: "
                    + world.getName() + " [" + chunk.getX() + ", " + chunk.getZ()
                    + "]. Originalių biomų kopija nešalinama: " + exception.getMessage());
        }
    }

    private byte[] captureBiomes(Chunk chunk) throws IOException {
        World world = chunk.getWorld();
        Map<Biome, Integer> palette = new HashMap<>();
        List<Biome> entries = new ArrayList<>();
        int[] cells = new int[(world.getMaxHeight() - world.getMinHeight()) / 4 * 16];
        int index = 0;
        int baseX = chunk.getX() << 4;
        int baseZ = chunk.getZ() << 4;
        for (int y = world.getMinHeight(); y < world.getMaxHeight(); y += 4) {
            for (int x = 0; x < 16; x += 4) {
                for (int z = 0; z < 16; z += 4) {
                    Biome biome = world.getBiome(baseX + x, y, baseZ + z);
                    Integer id = palette.get(biome);
                    if (id == null) {
                        id = entries.size();
                        entries.add(biome);
                        palette.put(biome, id);
                    }
                    cells[index++] = id;
                }
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(new GZIPOutputStream(bytes))) {
            output.writeInt(1);
            output.writeInt(world.getMinHeight());
            output.writeInt(world.getMaxHeight());
            output.writeInt(entries.size());
            for (Biome biome : entries) {
                output.writeUTF(biome.getKey().toString());
            }
            for (int cell : cells) {
                output.writeInt(cell);
            }
        }
        return bytes.toByteArray();
    }

    private Biome[] readBiomes(World world, byte[] bytes) throws IOException {
        try (DataInputStream input = new DataInputStream(
                new GZIPInputStream(new ByteArrayInputStream(bytes)))) {
            if (input.readInt() != 1) {
                throw new IOException("Nežinoma biomų kopijos versija");
            }
            int minY = input.readInt();
            int maxY = input.readInt();
            if (minY != world.getMinHeight() || maxY != world.getMaxHeight()) {
                throw new IOException("Pasikeitęs pasaulio aukštis");
            }
            int cellCount = (maxY - minY) / 4 * 16;
            int paletteSize = input.readInt();
            if (paletteSize < 1 || paletteSize > cellCount) {
                throw new IOException("Sugadinta biomų paletė");
            }
            Biome[] palette = new Biome[paletteSize];
            for (int i = 0; i < paletteSize; i++) {
                String name = input.readUTF();
                NamespacedKey key = NamespacedKey.fromString(name);
                Biome biome = key == null ? null : Registry.BIOME.get(key);
                if (biome == null) {
                    throw new IOException("Nerastas originalus biomas: " + name);
                }
                palette[i] = biome;
            }
            Biome[] biomes = new Biome[cellCount];
            for (int i = 0; i < cellCount; i++) {
                int id = input.readInt();
                if (id < 0 || id >= paletteSize) {
                    throw new IOException("Sugadintas biomo numeris");
                }
                biomes[i] = palette[id];
            }
            return biomes;
        }
    }

    private boolean applyBiomes(Chunk chunk, Biome[] originals, Biome replacement) {
        World world = chunk.getWorld();
        int baseX = chunk.getX() << 4;
        int baseZ = chunk.getZ() << 4;
        int index = 0;
        boolean changed = false;
        for (int y = world.getMinHeight(); y < world.getMaxHeight(); y += 4) {
            for (int x = 0; x < 16; x += 4) {
                for (int z = 0; z < 16; z += 4) {
                    Biome biome = originals == null ? replacement : originals[index];
                    index++;
                    if (!world.getBiome(baseX + x, y, baseZ + z).equals(biome)) {
                        world.setBiome(baseX + x, y, baseZ + z, biome);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }
}