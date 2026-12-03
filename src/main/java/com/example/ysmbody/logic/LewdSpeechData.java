package com.example.ysmbody.logic;

import net.minecraft.util.RandomSource;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class LewdSpeechData {
    private static List<String> cachedLines = null;

    private static synchronized void ensureLoaded() {
        if (cachedLines != null) return;
        List<String> list = new ArrayList<>(500);
        try (InputStream is = LewdSpeechData.class.getResourceAsStream("/assets/ysmbody/texts/lewd_lines.txt")) {
            if (is != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String trimmed = line.trim();
                        if (!trimmed.isEmpty()) {
                            list.add(trimmed);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (list.isEmpty()) {
            list.add("哈啊♡人家受不了了♡快点来干人家嘛♡");
        }
        cachedLines = list;
    }

    public static String getRandomLine(RandomSource random) {
        ensureLoaded();
        return cachedLines.get(random.nextInt(cachedLines.size()));
    }
}
