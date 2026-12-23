package com.komainu.moxia.vdm;

import java.io.IOException;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Los VDM de una carpeta ({@code config/komaedit/vdm/}): los EXR que haya y los de serie. Uno con el nombre de uno de
 * serie lo sustituye. Los leídos se guardan en memoria mientras el archivo no cambie.
 */
public final class VdmCatalog {
    static final String README = "LEEME.txt";
    static final int MAX_READY = 24;
    private static final long MAX_FILE_BYTES = 64L * 1024 * 1024;
    private static final String EXTENSION = ".exr";
    private static final String NAME = "[a-z0-9_\\-]{1,64}";

    private final Path directory;
    /** Los últimos usados: cada uno ocupa un mega. */
    private final Map<Path, Cached> cache = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Path, Cached> eldest) {
            return size() > MAX_READY;
        }
    });

    private record Cached(long version, VdmMap map) {
    }

    public VdmCatalog(Path directory) {
        this.directory = directory;
    }

    public Path directory() {
        return directory;
    }

    /** Crea la carpeta con un {@value #README}; {@code true} si lo ha escrito ahora. */
    public boolean writeReadme() throws IOException {
        Files.createDirectories(directory);
        Path readme = directory.resolve(README);
        if (Files.exists(readme)) {
            return false;
        }
        Files.writeString(readme, """
                VDM propios de KomaEdit
                =======================

                Un VDM (mapa de desplazamiento vectorial) es un relieve con voladizos: cada punto de un plano se mueve
                hacia fuera y también de lado. Los de serie (%s) van dentro del mod.

                Para usar uno propio, deja aquí su EXR y úsalo con /komaedit pincel vdm <nombre>. El nombre solo puede
                llevar letras, números, - y _. Con el nombre de uno de serie, lo sustituye.

                Vale lo que exportan Blender (complemento «VDM Brush Baker») y ZBrush:
                - OpenEXR normal, de 16 o 32 bits, sin comprimir o con ZIP, ZIPS o RLE (no PIZ ni DWA).
                - R es derecha, G arriba y B hacia fuera.
                - Hasta 4096 × 4096 y 64 MB. Se reduce a 256 × 256, que ya es más fino que los bloques.

                Lo que mida menos de un bloque se pierde: un VDM con mucho detalle pide un radio grande.
                """.formatted(String.join(", ", VdmLibrary.names())));
        return true;
    }

    /** Un EXR de la carpeta. {@code version} cambia cuando cambia el archivo. */
    public record Entry(String name, long version) {
    }

    /** Los de la carpeta, por orden alfabético. No los lee: solo mira sus nombres y fechas. */
    public List<Entry> entries() {
        TreeMap<String, Entry> entries = new TreeMap<>();
        if (Files.isDirectory(directory)) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
                for (Path file : files) {
                    String name = name(file);
                    if (name != null && Files.isRegularFile(file)) {
                        entries.putIfAbsent(name, new Entry(name, version(file)));
                    }
                }
            } catch (IOException ignored) {
                // Sin carpeta legible quedan los de serie.
            }
        }
        return List.copyOf(entries.values());
    }

    /** El EXR de ese nombre, o {@code null} si no hay. */
    public Entry entry(String input) throws IOException {
        String name = normalize(input);
        Path real = find(name);
        return real == null ? null : new Entry(name, version(real));
    }

    private static long version(Path file) throws IOException {
        return Files.getLastModifiedTime(file).toMillis() * 31L + Files.size(file);
    }

    public List<String> own() {
        return entries().stream().map(Entry::name).toList();
    }

    /** Los de serie y, detrás, los de la carpeta que no se llaman como uno de ellos. */
    public List<String> names() {
        List<String> names = new ArrayList<>(VdmLibrary.names());
        for (String name : own()) {
            if (!names.contains(name)) {
                names.add(name);
            }
        }
        return names;
    }

    /** Si {@link #load} lo da al momento: es de serie o ya está leído. */
    public boolean ready(String input) throws IOException {
        Path real = find(normalize(input));
        return real == null || cached(real) != null;
    }

    /**
     * Un VDM por su nombre, con o sin {@code .exr}: el de la carpeta y, si no, el de serie. Un enlace que salga de la
     * carpeta no se sigue.
     *
     * @throws IllegalArgumentException si no hay ninguno con ese nombre
     * @throws IOException              si el archivo no se puede leer, con el porqué
     */
    public VdmMap load(String input) throws IOException {
        String name = normalize(input);
        Path real = find(name);
        if (real == null) {
            if (VdmLibrary.has(name)) {
                return VdmLibrary.get(name);
            }
            throw new IllegalArgumentException("No hay ningún VDM «" + name + "». Hay: " + String.join(", ", names())
                    + "; los tuyos van en " + directory + " (EXR)");
        }
        VdmMap ready = cached(real);
        if (ready != null) {
            return ready;
        }
        long version = version(real);
        if (Files.size(real) > MAX_FILE_BYTES) {
            throw new IOException("pasa de 64 MB");
        }
        VdmMap map;
        try (SeekableByteChannel channel = Files.newByteChannel(real)) {
            map = VdmMap.of(name, ExrImage.read(channel, VdmMap.MAX_SIDE));
        }
        cache.put(real, new Cached(version, map));
        return map;
    }

    private VdmMap cached(Path real) throws IOException {
        Cached cached = cache.get(real);
        return cached != null && cached.version == version(real) ? cached.map : null;
    }

    /** El archivo de un nombre, o {@code null} si no hay. */
    private Path find(String name) throws IOException {
        if (!Files.isDirectory(directory)) {
            return null;
        }
        Path found = null;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
            for (Path file : files) {
                if (name.equals(name(file)) && Files.isRegularFile(file)) {
                    found = file;
                    break;
                }
            }
        }
        if (found == null) {
            return null;
        }
        Path real = found.toRealPath();
        if (!real.startsWith(directory.toRealPath())) {
            throw new IllegalArgumentException("El VDM " + name + " apunta fuera de " + directory);
        }
        return real;
    }

    /** El nombre de un EXR, o {@code null} si no es un EXR o el nombre no vale. */
    private static String name(Path file) {
        String text = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!text.endsWith(EXTENSION)) {
            return null;
        }
        String name = text.substring(0, text.length() - EXTENSION.length());
        return name.matches(NAME) ? name : null;
    }

    static String normalize(String input) {
        String name = input == null ? "" : input.strip().toLowerCase(Locale.ROOT);
        if (name.endsWith(EXTENSION)) {
            name = name.substring(0, name.length() - EXTENSION.length());
        }
        name = name.replace("ñ", "n").replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o")
                .replace("ú", "u");
        if (!name.matches(NAME)) {
            throw new IllegalArgumentException("Nombre de VDM no válido: " + input
                    + " (solo letras, números, - y _)");
        }
        return name;
    }
}
