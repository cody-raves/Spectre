package net.spectre.client.gui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWImage.Buffer;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class WindowIcon {
   private static final Logger LOGGER = LoggerFactory.getLogger("Spectre");
   private static final int[] SIZES = new int[]{16, 32, 48, 64, 128, 256};

   private WindowIcon() {
   }

   public static void apply(long window) {
      int platform = GLFW.glfwGetPlatform();
      if (platform == 393217 || platform == 393220) {
         String customPath = net.spectre.client.module.impl.client.WindowsModule.customIconPath();
         if (!customPath.isEmpty() && applyCustom(window, customPath)) {
            return;
         }

         List<ByteBuffer> pixels = new ArrayList<>(SIZES.length);

         try {
            MemoryStack stack = MemoryStack.stackPush();

            label130: {
               try {
                  Buffer images = GLFWImage.malloc(SIZES.length, stack);
                  int count = 0;

                  for (int size : SIZES) {
                     ByteBuffer image = load("/assets/spectre/icons/icon_" + size + ".png", stack);
                     if (image != null) {
                        pixels.add(image);
                        images.position(count++);
                        images.width(size);
                        images.height(size);
                        images.pixels(image);
                     }
                  }

                  if (count == 0) {
                     break label130;
                  }

                  images.position(0);
                  images.limit(count);
                  GLFW.glfwSetWindowIcon(window, images);
               } catch (Throwable var17) {
                  if (stack != null) {
                     try {
                        stack.close();
                     } catch (Throwable var16) {
                        var17.addSuppressed(var16);
                     }
                  }

                  throw var17;
               }

               if (stack != null) {
                  stack.close();
               }

               return;
            }

            if (stack != null) {
               stack.close();
            }
         } finally {
            pixels.forEach(STBImage::stbi_image_free);
         }
      }
   }

   private static boolean applyCustom(long window, String path) {
      IntBuffer width = MemoryUtil.memAllocInt(1);
      IntBuffer height = MemoryUtil.memAllocInt(1);
      IntBuffer channels = MemoryUtil.memAllocInt(1);
      ByteBuffer pixels = null;
      try {
         pixels = STBImage.stbi_load(path, width, height, channels, 4);
         if (pixels == null) {
            LOGGER.warn("[Spectre] Could not load custom window icon '{}': {}", path, STBImage.stbi_failure_reason());
            return false;
         }
         if (width.get(0) <= 0 || height.get(0) <= 0 || width.get(0) > 1024 || height.get(0) > 1024) {
            LOGGER.warn("[Spectre] Ignoring custom window icon '{}' with unsupported dimensions {}x{}", path, width.get(0), height.get(0));
            return false;
         }
         try (MemoryStack stack = MemoryStack.stackPush()) {
            GLFWImage.Buffer image = GLFWImage.malloc(1, stack);
            image.position(0);
            image.width(width.get(0));
            image.height(height.get(0));
            image.pixels(pixels);
            GLFW.glfwSetWindowIcon(window, image);
         }
         return true;
      } catch (RuntimeException exception) {
         LOGGER.warn("[Spectre] Failed to apply custom window icon '{}'", path, exception);
         return false;
      } finally {
         if (pixels != null) {
            STBImage.stbi_image_free(pixels);
         }
         MemoryUtil.memFree(width);
         MemoryUtil.memFree(height);
         MemoryUtil.memFree(channels);
      }
   }

   private static ByteBuffer load(String resource, MemoryStack stack) {
      try {
         ByteBuffer var8;
         try (InputStream in = WindowIcon.class.getResourceAsStream(resource)) {
            if (in == null) {
               return null;
            }

            byte[] bytes = in.readAllBytes();
            ByteBuffer file = MemoryUtil.memAlloc(bytes.length);

            try {
               file.put(bytes).flip();
               IntBuffer w = stack.mallocInt(1);
               IntBuffer h = stack.mallocInt(1);
               IntBuffer channels = stack.mallocInt(1);
               var8 = STBImage.stbi_load_from_memory(file, w, h, channels, 4);
            } finally {
               MemoryUtil.memFree(file);
            }
         }

         return var8;
      } catch (RuntimeException | IOException var17) {
         LOGGER.warn("[Spectre+] Failed to load window icon {}", resource, var17);
         return null;
      }
   }
}
