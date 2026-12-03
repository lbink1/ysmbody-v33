package com.example.ysmbody.logic;

import com.example.ysmbody.data.ShopSavedData;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.ModFileScanData;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class YsmModelCatalog {
    public record ModelEntry(String modelId, String textureId) {}

    private static final Map<String, String> RUNTIME_DISCOVERED_MODELS = new ConcurrentHashMap<>();
    private static List<ModelEntry> cachedModels = null;
    private static long lastScanMs = 0L;

    public static void registerDiscoveredModels(Map<String, String> models) {
        if (models == null || models.isEmpty()) return;
        boolean added = false;
        for (Map.Entry<String, String> e : models.entrySet()) {
            String m = e.getKey();
            if (m != null && !m.isBlank() && !"default".equals(m)) {
                String tex = (e.getValue() == null || e.getValue().isBlank()) ? "-" : e.getValue();
                String prev = RUNTIME_DISCOVERED_MODELS.get(m);
                if (prev == null || (!"-".equals(tex) && !tex.equals(prev))) {
                    RUNTIME_DISCOVERED_MODELS.put(m, tex);
                    added = true;
                }
            }
        }
        if (added) {
            lastScanMs = 0L;
        }
    }

    public static ModelEntry pickRandomModel(ServerLevel level) {
        List<ModelEntry> pool = getAvailableModels(level);
        if (pool.isEmpty()) {
            return new ModelEntry("default", "-");
        }
        return pool.get(level.random.nextInt(pool.size()));
    }

    public static synchronized List<ModelEntry> getAvailableModels(ServerLevel level) {
        long now = System.currentTimeMillis();
        // 仅当缓存中包含真实非默认模型时才命中缓存，避免 YSM 尚未加载完毕时把 default 死锁缓存
        boolean hasRealCached = cachedModels != null && cachedModels.stream().anyMatch(m -> !"default".equals(m.modelId()));
        if (hasRealCached && (now - lastScanMs) < 15_000L) {
            return cachedModels;
        }
        lastScanMs = now;
        Map<String, String> found = new LinkedHashMap<>(RUNTIME_DISCOVERED_MODELS);

        // 1. Recursively scan YSM game & config directories (custom, auth, cache, default, etc.)
        try {
            Path gameDir = FMLPaths.GAMEDIR.get();
            Path configDir = FMLPaths.CONFIGDIR.get();
            Path[] roots = new Path[]{
                    gameDir.resolve("yes_steve_model"),
                    configDir.resolve("yes_steve_model"),
                    gameDir.resolve("ysm"),
                    configDir.resolve("ysm")
            };
            for (Path root : roots) {
                if (Files.isDirectory(root)) {
                    scanDirRecursive(root, 0, 5, found);
                }
            }
        } catch (Throwable ignored) {
        }

        // 2. Deep-inspect YSM classes for static/singleton Maps and Collections of loaded models
        scanYsmInternalRegistry(found);

        // 3. Include any models already registered in ShopSavedData
        try {
            if (level != null) {
                ShopSavedData shop = ShopSavedData.get(level);
                for (String m : shop.getPurchasedOwners().keySet()) {
                    if (m != null && !m.isBlank() && !"default".equals(m)) {
                        found.putIfAbsent(m, "-");
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        if (found.size() > 1) {
            found.remove("default");
        }

        if (found.isEmpty()) {
            found.put("default", "-");
        }

        List<ModelEntry> result = new ArrayList<>(found.size());
        for (Map.Entry<String, String> e : found.entrySet()) {
            result.add(new ModelEntry(e.getKey(), e.getValue()));
        }
        cachedModels = result;
        return cachedModels;
    }

    private static void scanYsmInternalRegistry(Map<String, String> out) {
        try {
            IModFileInfo modInfo = ModList.get().getModFileById("yes_steve_model");
            if (modInfo != null) {
                ModFileScanData scanData = modInfo.getFile().getScanResult();
                for (ModFileScanData.ClassData cd : scanData.getClasses()) {
                    String clsName = cd.clazz().getClassName();
                    if (clsName.startsWith("com.elfmcys.yesstevemodel.")) {
                        try {
                            Class<?> cls = Class.forName(clsName, false, YsmModelCatalog.class.getClassLoader());
                            extractMapsFromClassOrSingletons(cls, out);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void extractMapsFromClassOrSingletons(Class<?> cls, Map<String, String> out) {
        try {
            for (Field f : cls.getDeclaredFields()) {
                f.setAccessible(true);
                if (Modifier.isStatic(f.getModifiers())) {
                    Object val = f.get(null);
                    if (val instanceof Map<?, ?> map) {
                        collectModelKeysFromMap(map, out);
                    } else if (val != null && val.getClass().getName().startsWith("com.elfmcys.yesstevemodel.")) {
                        for (Field inner : val.getClass().getDeclaredFields()) {
                            inner.setAccessible(true);
                            Object innerVal = inner.get(val);
                            if (innerVal instanceof Map<?, ?> innerMap) {
                                collectModelKeysFromMap(innerMap, out);
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void collectModelKeysFromMap(Map<?, ?> map, Map<String, String> out) {
        if (map == null || map.isEmpty() || map.size() > 5000) return;
        // 仅提取值类型为 YSM 内部模型对象（com.elfmcys.yesstevemodel.*）的 Map，防止把动画名、骨骼名、配置项等无效字符串混入皮肤池
        int validValueCount = 0;
        int checked = 0;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object v = entry.getValue();
            if (v == null) continue;
            checked++;
            if (v.getClass().getName().startsWith("com.elfmcys.yesstevemodel.")) {
                validValueCount++;
            }
            if (checked >= 5) break;
        }
        if (validValueCount == 0) return;

        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object k = entry.getKey();
            String keyStr = null;
            if (k instanceof String s) {
                keyStr = s;
            } else if (k != null && k.getClass().getName().contains("ResourceLocation")) {
                keyStr = k.toString();
            }
            if (keyStr != null && isValidModelIdCandidate(keyStr)) {
                out.putIfAbsent(keyStr, "-");
            }
        }
    }

    private static void collectModelKeysFromCollection(Collection<?> col, Map<String, String> out) {
        if (col == null || col.isEmpty()) return;
        for (Object item : col) {
            String keyStr = null;
            if (item instanceof String s) {
                keyStr = s;
            } else if (item != null && item.getClass().getName().contains("ResourceLocation")) {
                keyStr = item.toString();
            }
            if (keyStr != null && isValidModelIdCandidate(keyStr)) {
                out.putIfAbsent(keyStr, "-");
            }
        }
    }

    private static boolean isValidModelIdCandidate(String s) {
        if (s == null || s.isBlank() || "default".equals(s)) return false;
        String lower = s.toLowerCase();
        if (lower.endsWith(".png") || lower.endsWith(".json") || lower.endsWith(".ogg") || lower.endsWith(".wav") || lower.endsWith(".class")) return false;
        if (s.contains("\\") || s.startsWith("minecraft:") || s.startsWith("neoforge:") || s.startsWith("ysmbody:")) return false;
        if (s.contains(" ") && s.length() > 40) return false;
        if (s.length() == 36 && s.charAt(8) == '-' && s.charAt(13) == '-') return false;
        return true;
    }

    private static void scanDirRecursive(Path dir, int depth, int maxDepth, Map<String, String> out) {
        if (depth > maxDepth || !Files.isDirectory(dir)) return;
        String parentFolder = dir.getFileName() != null ? dir.getFileName().toString() : "";
        if (parentFolder.equalsIgnoreCase("cache") || parentFolder.equalsIgnoreCase("export")
                || parentFolder.equalsIgnoreCase("backup") || parentFolder.equalsIgnoreCase("default")) {
            return;
        }
        boolean isCategoryFolder = parentFolder.equalsIgnoreCase("custom") || parentFolder.equalsIgnoreCase("auth");
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path entry : stream) {
                String name = entry.getFileName().toString();
                if (name.startsWith(".")) continue;
                String lower = name.toLowerCase();
                if (Files.isDirectory(entry)) {
                    if (isModelFolder(entry)) {
                        String tex = findFirstTextureInFolder(entry);
                        out.putIfAbsent(name, tex);
                        if (isCategoryFolder) {
                            out.putIfAbsent(parentFolder + "/" + name, tex);
                        }
                    } else {
                        scanDirRecursive(entry, depth + 1, maxDepth, out);
                    }
                } else if (lower.endsWith(".ysm") || lower.endsWith(".zip")) {
                    String id = name.substring(0, name.length() - 4);
                    if (!id.isBlank() && !"default".equals(id)) {
                        out.putIfAbsent(id, "-");
                        if (isCategoryFolder) {
                            out.putIfAbsent(parentFolder + "/" + id, "-");
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isModelFolder(Path folder) {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
            for (Path f : stream) {
                String n = f.getFileName().toString().toLowerCase();
                if (n.equals("ysm.json") || n.equals("info.json") || n.endsWith(".geo.json") || n.endsWith(".animation.json")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static String findFirstTextureInFolder(Path folder) {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
            for (Path f : stream) {
                String n = f.getFileName().toString();
                if (n.toLowerCase().endsWith(".png") && !n.equalsIgnoreCase("icon.png")) {
                    return n.substring(0, n.length() - 4);
                }
            }
        } catch (Throwable ignored) {
        }
        return "-";
    }
}
