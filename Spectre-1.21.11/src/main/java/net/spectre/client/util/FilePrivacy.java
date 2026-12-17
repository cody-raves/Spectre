package net.spectre.client.util;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps files that hold login tokens or proxy passwords readable by the current
 * user only. Uses POSIX permissions where the file system supports them and the
 * portable java.io flags elsewhere (for example NTFS through the Windows ACL).
 */
@Environment(EnvType.CLIENT)
public final class FilePrivacy {
   private static final Logger LOGGER = LoggerFactory.getLogger("Spectre");
   private static final Set<PosixFilePermission> FILE = PosixFilePermissions.fromString("rw-------");
   private static final Set<PosixFilePermission> DIRECTORY = PosixFilePermissions.fromString("rwx------");

   private FilePrivacy() {
   }

   public static void restrictFile(Path path) {
      set(path, FILE);
   }

   public static void restrictDirectory(Path path) {
      set(path, DIRECTORY);
   }

   private static void set(Path path, Set<PosixFilePermission> permissions) {
      if (path == null) {
         return;
      }

      try {
         if (Files.getFileStore(path).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(path, permissions);
            return;
         }
      } catch (Exception ignored) {
         // Fall through to the portable flags below.
      }

      try {
         File file = path.toFile();
         boolean directory = file.isDirectory();
         file.setReadable(false, false);
         file.setReadable(true, true);
         file.setWritable(false, false);
         file.setWritable(true, true);
         if (directory) {
            file.setExecutable(false, false);
            file.setExecutable(true, true);
         }
      } catch (RuntimeException error) {
         LOGGER.debug("[Spectre] Could not restrict permissions on {}", path, error);
      }
   }
}
