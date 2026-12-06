package com.ussm.the_undervoid.client;

import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.MouseInfo;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Robot;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

public final class DesktopGlitch {
    private static Path launcherJar;

    private DesktopGlitch() {
    }

    static Process start(String message, long durationMs) throws IOException {
        if (launcherJar == null) {
            launcherJar = writeLauncherJar();
        }
        Path javaBin = Path.of(System.getProperty("java.home"), "bin");
        Path javaw = javaBin.resolve("javaw.exe");
        Path java = Files.isRegularFile(javaw) ? javaw : javaBin.resolve("java");
        Process process = new ProcessBuilder(java.toString(), "-Djava.awt.headless=false",
                "-cp", launcherJar.toString(), DesktopGlitch.class.getName(), Long.toString(durationMs))
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        try (var input = process.getOutputStream()) {
            input.write(message.getBytes(StandardCharsets.UTF_8));
        } catch (IOException exception) {
            process.destroy();
            throw exception;
        }
        return process;
    }

    private static Path writeLauncherJar() throws IOException {
        Path jar = Files.createTempFile("undervoid-desktop-glitch-", ".jar");
        jar.toFile().deleteOnExit();
        String className = DesktopGlitch.class.getName().replace('.', '/');
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String name : new String[]{className, className + "$Capture", className + "$GlitchView"}) {
                String resource = name + ".class";
                try (InputStream bytes = DesktopGlitch.class.getResourceAsStream("/" + resource)) {
                    if (bytes == null) {
                        throw new IOException("Missing desktop glitch class: " + resource);
                    }
                    output.putNextEntry(new JarEntry(resource));
                    bytes.transferTo(output);
                    output.closeEntry();
                }
            }
        }
        return jar;
    }

    public static void main(String[] args) {
        try {
            long durationMs = Long.parseLong(args[0]);
            String message = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
            Capture capture = capture();
            SwingUtilities.invokeLater(() -> show(capture, message, durationMs));
        } catch (Exception | LinkageError error) {
            System.exit(1);
        }
    }

    private static Capture capture() throws Exception {
        PointerInfo pointer = MouseInfo.getPointerInfo();
        GraphicsConfiguration display = pointer == null
                ? GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration()
                : pointer.getDevice().getDefaultConfiguration();
        Rectangle bounds = display.getBounds();
        BufferedImage image = new Robot(display.getDevice()).createScreenCapture(bounds);
        return new Capture(display, bounds, image,
                recolor(image, new float[]{1, 0, 0}, 0),
                recolor(image, new float[]{0, 1, 1}, 0),
                recolor(image, new float[]{-1, -1, -1}, 255));
    }

    private static BufferedImage recolor(BufferedImage image, float[] scales, float offset) {
        return new RescaleOp(scales, new float[]{offset, offset, offset}, null).filter(image, null);
    }

    private static void show(Capture capture, String message, long durationMs) {
        try {
            JWindow window = new JWindow(capture.display());
            window.setType(Window.Type.POPUP);
            window.setFocusableWindowState(false);
            window.setAutoRequestFocus(false);
            window.setAlwaysOnTop(true);
            window.setBounds(capture.bounds());
            GlitchView view = new GlitchView(capture, message, durationMs);
            window.setContentPane(view);
            window.setVisible(true);

            Timer timer = new Timer(33, event -> {
                if (view.progress() >= 1.0F) {
                    ((Timer) event.getSource()).stop();
                    window.dispose();
                    System.exit(0);
                } else {
                    view.repaint();
                }
            });
            timer.start();
        } catch (RuntimeException | LinkageError error) {
            System.exit(1);
        }
    }

    private static long now() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
    }

    private record Capture(GraphicsConfiguration display, Rectangle bounds, BufferedImage image,
                           BufferedImage red, BufferedImage cyan, BufferedImage inverted) {
    }

    private static final class GlitchView extends JComponent {
        private final Capture capture;
        private final String message;
        private final long durationMs;
        private final long startedAt = now();

        GlitchView(Capture capture, String message, long durationMs) {
            this.capture = capture;
            this.message = message;
            this.durationMs = durationMs;
        }

        float progress() {
            return Math.min(1.0F, (now() - startedAt) / (float) durationMs);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            try {
                paintGlitch(canvas);
            } finally {
                canvas.dispose();
            }
        }

        private void paintGlitch(Graphics2D canvas) {
            int width = getWidth();
            int height = getHeight();
            float progress = progress();
            float strength = Math.min(1.0F, (1.0F - progress) * 3);
            int frame = (int) (progress * 36);
            Random noise = new Random(frame);
            BufferedImage image = capture.image();
            canvas.drawImage(image, 0, 0, width, height, null);
            int separation = Math.round(width * 0.008F * strength);
            canvas.setComposite(AlphaComposite.SrcOver.derive(0.25F * strength));
            canvas.drawImage(capture.red(), -separation, 0, width, height, null);
            canvas.drawImage(capture.cyan(), separation, 0, width, height, null);
            canvas.setComposite(AlphaComposite.SrcOver);

            for (int band = 0; band < 18; band++) {
                if (noise.nextFloat() >= 0.38F) {
                    continue;
                }
                int top = band * height / 18;
                int bottom = (band + 1) * height / 18;
                int shift = Math.round((noise.nextFloat() - 0.5F) * width * 0.18F * strength);
                int imageTop = top * image.getHeight() / height;
                int imageBottom = bottom * image.getHeight() / height;
                BufferedImage strip = noise.nextInt(8) == 0 ? capture.inverted() : image;
                canvas.drawImage(strip, shift, top, width + shift, bottom,
                        0, imageTop, image.getWidth(), imageBottom, null);
                int alpha = Math.round(38 * strength);
                canvas.setColor(shift < 0 ? new Color(255, 0, 48, alpha) : new Color(0, 216, 255, alpha));
                canvas.fillRect(0, top, width, bottom - top);
            }

            for (int block = 0; block < 16; block++) {
                int x = noise.nextInt(width);
                int y = noise.nextInt(height);
                int shade = noise.nextBoolean() ? 235 : 15;
                canvas.setColor(new Color(shade, shade, shade, Math.round(70 * strength)));
                canvas.fillRect(x, y, 4 + noise.nextInt(Math.max(1, width / 14)), 1 + noise.nextInt(5));
            }

            canvas.setColor(new Color(0, 0, 0, Math.round(28 * strength)));
            for (int y = frame % 4; y < height; y += 4) {
                canvas.fillRect(0, y, width, 1);
            }

            canvas.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            canvas.setFont(new Font(Font.MONOSPACED, Font.BOLD, Math.max(19, Math.min(56, height / 18))));
            FontMetrics metrics = canvas.getFontMetrics();
            int textWidth = metrics.stringWidth(message);
            int x = (width - textWidth) / 2;
            int y = (height + metrics.getAscent() - metrics.getDescent()) / 2;
            canvas.setColor(new Color(0, 0, 0, Math.round(144 * strength)));
            canvas.fillRect(x - 12, y - metrics.getAscent() - 6, textWidth + 24, metrics.getHeight() + 12);
            int offset = Math.round(5 * strength);
            int alpha = Math.round(255 * strength);
            canvas.setColor(new Color(255, 24, 72, alpha));
            canvas.drawString(message, x - offset, y);
            canvas.setColor(new Color(0, 216, 255, alpha));
            canvas.drawString(message, x + offset, y);
            canvas.setColor(new Color(255, 255, 255, alpha));
            canvas.drawString(message, x, y);
        }
    }
}
