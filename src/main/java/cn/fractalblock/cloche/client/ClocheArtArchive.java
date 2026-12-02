package cn.fractalblock.cloche.client;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipFile;

final class ClocheArtArchive {
    private static final String RELEASE = "ImmersiveEngineering-1.21.1-12.4.2-194.jar";
    private static final String RELEASE_SHA256 = "45942985a4a4aebf265b8e22a0c54a96208637471f36f2532ff5d4911322debc";
    private static final int RELEASE_BYTES = 14_232_121;
    private static final int IO_TIMEOUT_MILLIS = 15_000;
    private static final String PREFIX = "assets/immersiveengineering/";
    // Offsets start after each local ZIP header in the byte-identical official releases.
    // The digests are for the original decompressed resource bytes.
    private static final List<Part> PARTS = List.of(
            new Part("models/item/cloche.json", 5_557_928, 376, 2619,
                    "8e78385be6b81be97fbe372d0240c20bf57794b24e2019d0dc997279398c2593"),
            new Part("models/block/metal_device/cloche.obj.ie", 4_980_220, 3378, 14950,
                    "eb091ecd6913f8f8d9721023f8592bea551967dfa46e634e01ebcd7b27a11214"),
            new Part("models/block/metal_device/cloche.mtl", 4_980_021, 102, 160,
                    "3958fc9cfe87492d03ea0781bcbc1a6c6c8941850fd8a0ee02fadbd6ecfd3d06"),
            new Part("textures/block/metal_device/cloche.png", 9_871_373, 1702, 1697,
                    "08d0cf150348b4430ae758185e970214a61c9d37a043d1706d445652b7eeea6b"),
            new Part("textures/block/wooden_decoration/treated_wood_vertical.png", 10_156_694, 341, 336,
                    "773739bd3084d7b83371cbb79d7b5fa01a30284073c542b9e5f6ed36d0c93244")
    );
    static final List<URI> OFFICIAL_SOURCES = List.of(
            URI.create("https://cdn.modrinth.com/data/tIm2nV03/versions/uNRARSH2/" + RELEASE),
            URI.create("https://mediafilez.forgecdn.net/files/6733/669/" + RELEASE)
    );

    private ClocheArtArchive() {}

    static Path cachePath(Path gameDirectory) {
        return gameDirectory.resolve("third-party").resolve("immersiveengineering").resolve(RELEASE + ".cloche-ranges");
    }

    static Map<String, byte[]> prepare(Path cache, List<URI> sources) throws IOException {
        IOException failure = new IOException("The official Immersive Engineering cloche resources are unavailable");
        if (Files.isRegularFile(cache)) {
            try {
                return readRangeCache(cache);
            } catch (IOException invalidCache) {
                failure.addSuppressed(invalidCache);
            }
        }
        Path localRelease = cache.resolveSibling(RELEASE);
        if (Files.isRegularFile(localRelease)) {
            try {
                return readVerifiedRelease(localRelease);
            } catch (IOException invalidRelease) {
                failure.addSuppressed(invalidRelease);
            }
        }
        for (URI source : sources) {
            try {
                return download(cache, source);
            } catch (IOException sourceFailure) {
                failure.addSuppressed(new IOException(source.getHost() + ": " + sourceFailure.getMessage(), sourceFailure));
            }
        }
        throw failure;
    }

    private static Map<String, byte[]> readRangeCache(Path file) throws IOException {
        Map<String, byte[]> assets = new HashMap<>();
        try (InputStream cache = Files.newInputStream(file)) {
            for (Part part : PARTS) assets.put(part.name(), part.decode(cache.readNBytes(part.compressedSize())));
            if (cache.read() != -1) throw new IOException("Unexpected cloche cache size");
        }
        return Map.copyOf(assets);
    }

    private static Map<String, byte[]> readVerifiedRelease(Path archive) throws IOException {
        MessageDigest digest = sha256();
        try (var original = new DigestInputStream(Files.newInputStream(archive), digest)) {
            if (Files.size(archive) != RELEASE_BYTES || original.transferTo(OutputStream.nullOutputStream()) != RELEASE_BYTES
                    || !HexFormat.of().formatHex(digest.digest()).equals(RELEASE_SHA256)) {
                throw new IOException("The local Immersive Engineering archive does not match its published SHA-256");
            }
        }
        Map<String, byte[]> assets = new HashMap<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (Part part : PARTS) {
                var entry = zip.getEntry(PREFIX + part.name());
                if (entry == null) throw new IOException("Missing cloche resource " + part.name());
                try (InputStream input = zip.getInputStream(entry)) {
                    assets.put(part.name(), part.verify(input.readNBytes(part.size() + 1)));
                }
            }
        }
        return Map.copyOf(assets);
    }

    private static Map<String, byte[]> download(Path cache, URI origin) throws IOException {
        Files.createDirectories(cache.getParent());
        Path temporary = Files.createTempFile(cache.getParent(), "cloche-", ".part");
        try {
            Map<String, byte[]> assets = new HashMap<>();
            try (OutputStream output = Files.newOutputStream(temporary)) {
                for (Part part : PARTS) {
                    byte[] compressed = fetchPart(origin, part);
                    assets.put(part.name(), part.decode(compressed));
                    output.write(compressed);
                }
            }
            try {
                Files.move(temporary, cache, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveFailure) {
                // A second instance using the same directory can have published the cache first.
                try {
                    return readRangeCache(cache);
                } catch (IOException invalidCache) {
                    moveFailure.addSuppressed(invalidCache);
                    throw moveFailure;
                }
            }
            return Map.copyOf(assets);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static byte[] fetchPart(URI origin, Part part) throws IOException {
        HttpURLConnection http = (HttpURLConnection) origin.toURL().openConnection();
        try {
            http.setConnectTimeout(IO_TIMEOUT_MILLIS);
            http.setReadTimeout(IO_TIMEOUT_MILLIS);
            http.setRequestProperty("User-Agent", "StellarIndustry/0.4 (Garden Cloche art)");
            http.setRequestProperty("Accept-Encoding", "identity");
            String range = part.offset() + "-" + (part.offset() + part.compressedSize() - 1);
            http.setRequestProperty("Range", "bytes=" + range);
            int status = http.getResponseCode();
            if (status != HttpURLConnection.HTTP_PARTIAL) throw new IOException("Expected HTTP 206, received " + status);
            if (!("bytes " + range + "/" + RELEASE_BYTES).equals(http.getHeaderField("Content-Range"))) {
                throw new IOException("Unexpected Content-Range for " + part.name());
            }
            try (InputStream body = http.getInputStream()) {
                return body.readNBytes(part.compressedSize() + 1);
            }
        } finally {
            http.disconnect();
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is unavailable", unavailable);
        }
    }

    private record Part(String name, int offset, int compressedSize, int size, String sha256) {
        byte[] decode(byte[] compressed) throws IOException {
            if (compressed.length != compressedSize) throw new IOException("Unexpected download size for " + name);
            Inflater inflater = new Inflater(true);
            // Raw deflate uses a dummy byte after the compressed stream in the JDK inflater.
            byte[] inputBytes = Arrays.copyOf(compressed, compressedSize + 1);
            try (var input = new InflaterInputStream(new ByteArrayInputStream(inputBytes), inflater)) {
                return verify(input.readNBytes(size + 1));
            } finally {
                inflater.end();
            }
        }

        byte[] verify(byte[] resource) throws IOException {
            if (resource.length != size || !HexFormat.of().formatHex(ClocheArtArchive.sha256().digest(resource)).equals(sha256)) {
                throw new IOException("SHA-256 did not match for " + name);
            }
            return resource;
        }
    }
}
