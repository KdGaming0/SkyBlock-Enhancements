package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The folder with the user's own PNG icons. Checks files before anything decodes them. */
public final class CustomIconFolder {

    static final int MAX_SIDE = 512;
    static final int MAX_BYTES = 2 * 1024 * 1024;

    private static final String EXTENSION = ".png";
    private static final int MAX_NAME_LENGTH = 100;
    private static final String UNSAFE_CHARACTERS = "/\\:*?\"<>|";
    /** The first bytes of every PNG, followed by the length and name of the part with its size. */
    private static final long PNG_SIGNATURE = 0x89504E470D0A1A0AL;
    private static final int HEADER_PART = 0x49484452;

    public enum Problem {
        NOT_PNG,
        TOO_MANY_PIXELS,
        TOO_MANY_BYTES,
        BAD_NAME,
        UNREADABLE
    }

    public record Refused(String name, Problem problem) {}

    /** File names that can be used, and files that cannot. */
    public record Result(List<String> names, List<Refused> refused) {
        public Result {
            names = List.copyOf(names);
            refused = List.copyOf(refused);
        }
    }

    private record Stamp(Path file, String name, long size, long modified) {}

    private final Path folder;
    private List<Stamp> listedStamps;
    private Result listed = new Result(List.of(), List.of());

    CustomIconFolder(Path folder) {
        this.folder = folder;
    }

    /** The folder itself, which is made if it is missing. */
    public Path open() throws IOException {
        return Files.createDirectories(folder);
    }

    /** Every file in the folder, sorted by name. Returns the same object until a file changes. */
    public Result list() {
        List<Stamp> stamps = stamps();
        if (stamps.equals(listedStamps)) {
            return listed;
        }
        List<String> names = new ArrayList<>();
        List<Refused> refused = new ArrayList<>();
        for (Stamp stamp : stamps) {
            Problem problem = check(stamp.file());
            if (problem == null && !(isSafeName(stamp.name()) && isFoundByName(stamp.name()))) {
                problem = Problem.BAD_NAME;
            }
            if (problem == null) {
                names.add(stamp.name());
            } else {
                refused.add(new Refused(stamp.name(), problem));
            }
        }
        listedStamps = stamps;
        listed = new Result(names, refused);
        return listed;
    }

    private List<Stamp> stamps() {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            List<Stamp> stamps = new ArrayList<>();
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                BasicFileAttributes attrs = isSystemFile(name) ? null : attributes(file);
                if (attrs != null && attrs.isRegularFile()) {
                    stamps.add(new Stamp(file, name, attrs.size(), attrs.lastModifiedTime().toMillis()));
                }
            }
            stamps.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
            return stamps;
        } catch (IOException | UncheckedIOException e) {
            SkyblockEnhancements.LOGGER.warn("Could not list the icons in {}", folder, e);
            return List.of();
        }
    }

    /** Null if there is no file, such as for a link to one that was deleted. */
    private static BasicFileAttributes attributes(Path file) {
        try {
            return Files.readAttributes(file, BasicFileAttributes.class);
        } catch (IOException e) {
            return null;
        }
    }

    /** False for a name with characters that this system cannot read, which does not lead back to its file. */
    private boolean isFoundByName(String name) {
        try {
            return Files.isRegularFile(folder.resolve(name));
        } catch (InvalidPathException e) {
            return false;
        }
    }

    /** The bytes of an icon, or null if it is missing or cannot be used. The name can come from a shared layout. */
    byte[] read(String name) {
        if (!isSafeName(name)) {
            return null;
        }
        try {
            Path file = folder.resolve(name);
            return Files.isRegularFile(file) && check(file) == null ? Files.readAllBytes(file) : null;
        } catch (IOException | InvalidPathException e) {
            SkyblockEnhancements.LOGGER.debug("Could not read the icon {}", name, e);
            return null;
        }
    }

    /**
     * Copies files into the folder. The names in the result are those of the copies, which can differ
     * if a name was taken. {@code canDecode} is only asked about files within the limits.
     */
    public Result importFiles(List<Path> files, Predicate<byte[]> canDecode) {
        List<String> names = new ArrayList<>();
        List<Refused> refused = new ArrayList<>();
        for (Path file : files) {
            String name = file.getFileName() != null ? file.getFileName().toString() : file.toString();
            Problem problem = Files.isRegularFile(file) ? check(file) : Problem.NOT_PNG;
            try {
                byte[] bytes = problem == null ? Files.readAllBytes(file) : null;
                if (bytes != null && !canDecode.test(bytes)) {
                    problem = Problem.UNREADABLE;
                }
                if (problem == null) {
                    names.add(save(name, bytes));
                }
            } catch (IOException e) {
                SkyblockEnhancements.LOGGER.warn("Could not copy the icon {}", file, e);
                problem = Problem.UNREADABLE;
            } catch (InvalidPathException e) {
                problem = Problem.BAD_NAME;
            }
            if (problem != null) {
                refused.add(new Refused(name, problem));
            }
        }
        return new Result(names, refused);
    }

    /** Returns the name it got. The same picture is not saved twice under one name. */
    private String save(String originalName, byte[] bytes) throws IOException {
        String stem = safeStem(originalName);
        for (int number = 1; ; number++) {
            String name = stem + (number == 1 ? "" : " (" + number + ")") + EXTENSION;
            Path target = folder.resolve(name);
            if (!Files.exists(target)) {
                AtomicFiles.writeBytes(target, bytes);
                return name;
            }
            if (Files.isRegularFile(target)
                    && Files.size(target) == bytes.length
                    && Arrays.equals(Files.readAllBytes(target), bytes)) {
                return name;
            }
        }
    }

    private static String safeStem(String name) {
        String stem = isPngName(name) ? name.substring(0, name.length() - EXTENSION.length()) : name;
        StringBuilder safe = new StringBuilder();
        for (int i = 0; i < stem.length() && safe.length() < MAX_NAME_LENGTH - 20; i++) {
            char c = stem.charAt(i);
            safe.append(isSafeCharacter(c) ? c : '_');
        }
        String result = safe.toString().strip();
        if (result.isEmpty()) {
            return "icon";
        }
        return result.startsWith(".") ? "_" + result.substring(1) : result;
    }

    /** Files that the operating system makes by itself. */
    private static boolean isSystemFile(String name) {
        return name.startsWith(".") || name.equalsIgnoreCase("desktop.ini") || name.equalsIgnoreCase("thumbs.db");
    }

    private static boolean isPngName(String name) {
        return name.toLowerCase(Locale.ROOT).endsWith(EXTENSION);
    }

    private static boolean isSafeCharacter(char c) {
        return !Character.isISOControl(c) && UNSAFE_CHARACTERS.indexOf(c) < 0;
    }

    /** Whether this is the name of a PNG right in the folder, and not a path to somewhere else. */
    static boolean isSafeName(String name) {
        return name != null
                && name.length() <= MAX_NAME_LENGTH
                && isPngName(name)
                && !name.startsWith(".")
                && name.chars().allMatch(c -> isSafeCharacter((char) c));
    }

    /** Null if the file can be used. Only reads its first bytes. */
    private static Problem check(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            Problem problem = checkHeader(in);
            return problem == null && Files.size(file) > MAX_BYTES ? Problem.TOO_MANY_BYTES : problem;
        } catch (IOException e) {
            return Problem.UNREADABLE;
        }
    }

    private static Problem checkHeader(InputStream in) throws IOException {
        DataInputStream data = new DataInputStream(in);
        try {
            if (data.readLong() != PNG_SIGNATURE) {
                return Problem.NOT_PNG;
            }
            data.readInt();
            if (data.readInt() != HEADER_PART) {
                return Problem.UNREADABLE;
            }
            int width = data.readInt();
            int height = data.readInt();
            if (width <= 0 || height <= 0) {
                return Problem.UNREADABLE;
            }
            return width > MAX_SIDE || height > MAX_SIDE ? Problem.TOO_MANY_PIXELS : null;
        } catch (EOFException e) {
            return Problem.NOT_PNG;
        }
    }
}
