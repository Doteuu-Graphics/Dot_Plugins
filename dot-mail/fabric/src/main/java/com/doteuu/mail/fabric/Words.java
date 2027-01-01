package com.doteuu.mail.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Names in one language, whatever the game itself speaks. A server only knows English, so the texts are read out of
 * the installed mods, and the game's own Korean ones come from Mojang once and are kept.
 */
final class Words {
    private static final Pattern SLOT = Pattern.compile("%(?:(\\d+)\\$)?([%sd])");
    private static final String VERSIONS = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private final Map<String, String> texts = new HashMap<>();

    static Words installed(String language) {
        Words words = new Words();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            for (Path root : mod.getRootPaths()) {
                Path assets = root.resolve("assets");
                if (!Files.isDirectory(assets)) {
                    continue;
                }
                try (DirectoryStream<Path> spaces = Files.newDirectoryStream(assets)) {
                    for (Path space : spaces) {
                        Path file = space.resolve("lang/" + language + ".json");
                        if (Files.isRegularFile(file)) {
                            words.add(file);
                        }
                    }
                } catch (IOException | RuntimeException e) {
                    DotMail.LOG.debug("no texts from {}: {}", mod.getMetadata().getId(), e.toString());
                }
            }
        }
        return words;
    }

    private void add(Path file) throws IOException {
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            json.entrySet().forEach(e -> {
                if (e.getValue().isJsonPrimitive()) {
                    texts.putIfAbsent(e.getKey(), e.getValue().getAsString());
                }
            });
        } catch (RuntimeException e) {
            DotMail.LOG.debug("skipped {}: {}", file, e.toString());
        }
    }

    /** The name, or null when this language has none for it. */
    String name(Component name) {
        boolean known = name.getContents() instanceof TranslatableContents t ? texts.containsKey(t.getKey()) : true;
        return known ? text(name) : null;
    }

    private String text(Component c) {
        StringBuilder out = new StringBuilder();
        if (c.getContents() instanceof TranslatableContents t) {
            String fallback = t.getFallback() == null ? t.getKey() : t.getFallback();
            out.append(fill(texts.getOrDefault(t.getKey(), fallback), t.getArgs()));
        } else {
            c.getContents().visit((FormattedText.ContentConsumer<Object>) s -> {
                out.append(s);
                return Optional.empty();
            });
        }
        c.getSiblings().forEach(s -> out.append(text(s)));
        return out.toString();
    }

    private String fill(String template, Object[] args) {
        int[] next = {0};
        return SLOT.matcher(template).replaceAll(m -> {
            if (m.group(2).equals("%")) {
                return "%";
            }
            int i = m.group(1) != null ? Integer.parseInt(m.group(1)) - 1 : next[0]++;
            Object arg = i >= 0 && i < args.length ? args[i] : "";
            return Matcher.quoteReplacement(arg instanceof Component c ? text(c) : String.valueOf(arg));
        });
    }

    // ---- the game's own Korean texts, checked against the hash Mojang publishes ----

    /** Adds them; needs the internet the first time. */
    void addMojangs(String language) throws Exception {
        String version = SharedConstants.getCurrentVersion().getId();
        Path file = FabricLoader.getInstance().getGameDir().resolve(".cache/dot-mail/" + language + "-" + version + ".json");
        if (!Files.exists(file)) {
            JsonObject entry = null;
            for (var v : json(VERSIONS).getAsJsonArray("versions")) {
                if (v.getAsJsonObject().get("id").getAsString().equals(version)) {
                    entry = v.getAsJsonObject();
                }
            }
            if (entry == null) {
                throw new IOException("Mojang does not list " + version);
            }
            JsonObject index = json(json(entry.get("url").getAsString()).getAsJsonObject("assetIndex").get("url").getAsString());
            String hash = index.getAsJsonObject("objects").getAsJsonObject("minecraft/lang/" + language + ".json").get("hash").getAsString();
            byte[] bytes = get("https://resources.download.minecraft.net/" + hash.substring(0, 2) + "/" + hash);
            if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes)).equals(hash)) {
                throw new IOException("the downloaded language file is damaged");
            }
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, bytes);
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        add(file);
    }

    private static JsonObject json(String url) throws Exception {
        return JsonParser.parseString(new String(get(url), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static byte[] get(String url) throws Exception {
        URI uri = new URI(url);
        if (!"https".equals(uri.getScheme()) || !uri.getHost().endsWith(".mojang.com") && !uri.getHost().equals("resources.download.minecraft.net")) {
            throw new IOException("not Mojang: " + uri.getHost());
        }
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpResponse<byte[]> answer = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofByteArray());
        if (answer.statusCode() != 200) {
            throw new IOException(uri.getHost() + " answered " + answer.statusCode());
        }
        return answer.body();
    }
}
