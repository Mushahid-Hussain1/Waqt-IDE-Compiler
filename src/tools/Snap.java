package tools;

import waqt.ui.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;

/** xvfb-run java -cp out tools.Snap outDir light|dark programFile|- view1 view2 ...   -> one PNG per view (screenshots of the real window) */
public class Snap {
    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]); dir.mkdirs();
        boolean dark = a[1].equals("dark");
        String code = a[2].equals("-") ? null : new String(Files.readAllBytes(Paths.get(a[2])), "UTF-8");
        final App[] app = new App[1];
        SwingUtilities.invokeAndWait(() -> { app[0] = new App(); app[0].start(); });
        Thread.sleep(600);
        if (dark) SwingUtilities.invokeAndWait(() -> app[0].setDarkForTest(true));
        if (code != null) SwingUtilities.invokeAndWait(() -> app[0].setSource(code, "snap.waqt"));
        Thread.sleep(500);
        for (int i = 3; i < a.length; i++) {
            final String id = a[i];
            SwingUtilities.invokeAndWait(() -> app[0].showView(id));
            Thread.sleep(700);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    JFrame f = app[0].frame(); Container c = f.getContentPane();
                    BufferedImage im = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = im.createGraphics(); c.paint(g); g.dispose();
                    ImageIO.write(im, "png", new File(dir, id + (dark ? "_dark" : "") + ".png"));
                } catch (Exception e) { e.printStackTrace(); }
            });
        }
        System.exit(0);
    }
}
