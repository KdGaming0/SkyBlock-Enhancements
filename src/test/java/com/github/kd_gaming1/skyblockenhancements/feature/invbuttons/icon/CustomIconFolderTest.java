package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIconFolder.Problem;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIconFolder.Refused;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIconFolder.Result;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomIconFolderTest {

    @TempDir
    Path directory;

    private Path folder;
    private Path downloads;
    private CustomIconFolder icons;

    @BeforeEach
    void createFolders() throws IOException {
        folder = directory.resolve("icons");
        downloads = Files.createDirectory(directory.resolve("downloads"));
        icons = new CustomIconFolder(folder);
    }

    private static byte[] png(int width, int height, int color) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, color);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private Path download(String name, byte[] bytes) throws IOException {
        return Files.write(downloads.resolve(name), bytes);
    }

    private Result importAll(Path... files) {
        return icons.importFiles(List.of(files), _ -> true);
    }

    @Test
    void copiesPicturesAndListsThemByName() throws IOException {
        byte[] sword = png(16, 16, 1);
        Result result = importAll(download("Sword.png", sword), download("bow.PNG", png(512, 512, 2)));

        assertEquals(List.of("Sword.png", "bow.png"), result.names());
        assertEquals(List.of(), result.refused());
        assertEquals(List.of("bow.png", "Sword.png"), icons.list().names());
        assertArrayEquals(sword, icons.read("Sword.png"));
        assertTrue(Files.exists(downloads.resolve("Sword.png")));
    }

    @Test
    void refusesWhatIsNotASmallPng() throws IOException {
        byte[] heavy = Arrays.copyOf(png(16, 16, 1), CustomIconFolder.MAX_BYTES + 1);
        Path subfolder = Files.createDirectory(downloads.resolve("folder.png"));

        Result result = importAll(
                download("wide.png", png(513, 16, 1)),
                download("tall.png", png(16, 513, 1)),
                download("heavy.png", heavy),
                download("text.png", "hello, this is not a picture".getBytes()),
                download("empty.png", new byte[0]),
                subfolder,
                downloads.resolve("missing.png"));

        assertEquals(List.of(), result.names());
        assertEquals(
                List.of(
                        new Refused("wide.png", Problem.TOO_MANY_PIXELS),
                        new Refused("tall.png", Problem.TOO_MANY_PIXELS),
                        new Refused("heavy.png", Problem.TOO_MANY_BYTES),
                        new Refused("text.png", Problem.NOT_PNG),
                        new Refused("empty.png", Problem.NOT_PNG),
                        new Refused("folder.png", Problem.NOT_PNG),
                        new Refused("missing.png", Problem.NOT_PNG)),
                result.refused());
        assertFalse(Files.exists(folder));
    }

    @Test
    void refusesPicturesThatCannotBeDecoded() throws IOException {
        Result result = icons.importFiles(List.of(download("broken.png", png(16, 16, 1))), _ -> false);
        assertEquals(List.of(new Refused("broken.png", Problem.UNREADABLE)), result.refused());
        assertEquals(List.of(), icons.list().names());
    }

    @Test
    void doesNotDecodeBeforeCheckingTheLimits() throws IOException {
        icons.importFiles(List.of(download("wide.png", png(513, 1, 1))), _ -> {
            throw new AssertionError("Decoded");
        });
    }

    @Test
    void keepsPicturesWithTheSameName() throws IOException {
        Path file = download("icon.png", png(16, 16, 1));
        assertEquals(List.of("icon.png"), importAll(file).names());
        assertEquals(List.of("icon.png"), importAll(file).names());
        download("icon.png", png(16, 16, 2));
        assertEquals(List.of("icon (2).png"), importAll(file).names());
        assertEquals(List.of("icon.png"), importAll(folder.resolve("icon.png")).names());
        assertArrayEquals(png(16, 16, 1), icons.read("icon.png"));
    }

    @Test
    void namesFromLayoutsCannotLeaveTheFolder() throws IOException {
        Files.createDirectories(folder);
        Files.write(directory.resolve("secret.png"), png(16, 16, 1));
        for (String name : Arrays.asList(
                null, "", "../secret.png", "..\\secret.png", "sub/icon.png", "C:icon.png", ".png", ".hidden.png",
                "icon.txt", "icon\0.png", directory.resolve("secret.png").toString(), "a".repeat(200) + ".png")) {
            assertFalse(CustomIconFolder.isSafeName(name), name);
            assertNull(icons.read(name));
        }
        assertTrue(CustomIconFolder.isSafeName("My icon (2).png"));
        assertTrue(CustomIconFolder.isSafeName("sværd.PNG"));
        assertNull(icons.read("missing.png"));
    }

    @Test
    void longNamesAreCutToOneThatCanBeRead() throws IOException {
        String name = importAll(download("a".repeat(200) + ".png", png(16, 16, 1))).names().getFirst();
        assertTrue(CustomIconFolder.isSafeName(name));
        assertEquals(List.of(name), icons.list().names());
    }

    @Test
    void noticesChangesInTheFolder() throws IOException {
        Result none = icons.list();
        assertEquals(List.of(), none.names());
        assertSame(none, icons.list());

        icons.open();
        Files.write(folder.resolve("big.png"), png(600, 600, 1));
        Files.write(folder.resolve("fine.png"), png(16, 16, 1));
        Files.writeString(folder.resolve("photo.jpg"), "Not a PNG, but someone may wonder why");
        Files.write(folder.resolve("renamed.txt"), png(16, 16, 1));
        Files.writeString(folder.resolve("Thumbs.db"), "ignored");
        Files.writeString(folder.resolve(".hidden"), "ignored");
        Files.createDirectory(folder.resolve("ignored"));
        Result changed = icons.list();
        assertNotSame(none, changed);
        assertEquals(List.of("fine.png"), changed.names());
        assertEquals(
                List.of(
                        new Refused("big.png", Problem.TOO_MANY_PIXELS),
                        new Refused("photo.jpg", Problem.NOT_PNG),
                        new Refused("renamed.txt", Problem.BAD_NAME)),
                changed.refused());
        assertNull(icons.read("big.png"));
        assertSame(changed, icons.list());

        Files.delete(folder.resolve("fine.png"));
        assertEquals(List.of(), icons.list().names());
    }

    @Test
    void aBrokenLinkDoesNotHideTheOtherIcons() throws IOException {
        icons.open();
        Files.write(folder.resolve("fine.png"), png(16, 16, 1));
        try {
            Files.createSymbolicLink(folder.resolve("broken.png"), downloads.resolve("deleted.png"));
        } catch (IOException | UnsupportedOperationException e) {
            assumeTrue(false, "Links are not allowed here");
        }
        assertEquals(List.of("fine.png"), icons.list().names());
        assertEquals(List.of(), icons.list().refused());
    }
}
