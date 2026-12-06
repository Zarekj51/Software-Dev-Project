package ems.ui;

import java.awt.Color;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.InsetsUIResource;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;

final class EmsTheme extends DefaultMetalTheme {
    static final ColorUIResource BACKGROUND = new ColorUIResource(0x142234);
    static final ColorUIResource TEXT = new ColorUIResource(0xF0F4FA);
    static final ColorUIResource MUTED = new ColorUIResource(0xB9C5D6);
    static final ColorUIResource OUTLINE = new ColorUIResource(0x59677D);
    static final ColorUIResource ACCENT = new ColorUIResource(0x53DAB4);
    static final ColorUIResource FIELD = new ColorUIResource(0x19283B);
    private static final ColorUIResource SURFACE = new ColorUIResource(0x233246);
    private static final ColorUIResource SELECTION = new ColorUIResource(0x21575E);

    static void install() {
        MetalLookAndFeel.setCurrentTheme(new EmsTheme());
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (javax.swing.UnsupportedLookAndFeelException error) {
            throw new IllegalStateException("Swing could not initialize the EMS theme.", error);
        }

        for (String type : new String[]{"TextField", "PasswordField", "FormattedTextField"}) {
            UIManager.put(type + ".background", FIELD);
            UIManager.put(type + ".foreground", TEXT);
            UIManager.put(type + ".caretForeground", ACCENT);
            UIManager.put(type + ".selectionBackground", SELECTION);
            UIManager.put(type + ".selectionForeground", TEXT);
            UIManager.put(type + ".border", BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(OUTLINE),
                    BorderFactory.createEmptyBorder(7, 9, 7, 9)));
        }
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.background", BACKGROUND);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Button.margin", new InsetsUIResource(7, 12, 7, 12));
        UIManager.put("Button.select", SELECTION);
        UIManager.put("Button.focus", ACCENT);
        UIManager.put("Button.disabledText", MUTED);
        UIManager.put("ComboBox.background", SURFACE);
        UIManager.put("ComboBox.foreground", TEXT);
        UIManager.put("Table.background", FIELD);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.gridColor", OUTLINE);
        UIManager.put("TableHeader.background", SURFACE);
        UIManager.put("TableHeader.foreground", TEXT);
        UIManager.put("Viewport.background", FIELD);
        UIManager.put("Table.selectionBackground", SELECTION);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("TitledBorder.titleColor", MUTED);
        UIManager.put("ToolTip.background", SURFACE);
        UIManager.put("ToolTip.foreground", TEXT);
    }

    static ImageIcon logo(boolean full, int width) {
        String file = full ? "example-full-transparent.png" : "example-icon-transparent.png";
        var resource = EmsTheme.class.getResource("/assets/" + file);
        try {
            BufferedImage source = resource == null
                    ? ImageIO.read(Path.of("assets", file).toFile()) : ImageIO.read(resource);
            if (source == null) return null;
            int height = Math.max(1, width * source.getHeight() / source.getWidth());
            return new ImageIcon(source.getScaledInstance(width, height, Image.SCALE_SMOOTH), "Example");
        } catch (IOException error) {
            return null;
        }
    }

    @Override public String getName() { return "EMS Dark"; }
    @Override protected ColorUIResource getPrimary1() { return OUTLINE; }
    @Override protected ColorUIResource getPrimary2() { return SELECTION; }
    @Override protected ColorUIResource getPrimary3() { return SURFACE; }
    @Override protected ColorUIResource getSecondary1() { return OUTLINE; }
    @Override protected ColorUIResource getSecondary2() { return SURFACE; }
    @Override protected ColorUIResource getSecondary3() { return BACKGROUND; }
    @Override protected ColorUIResource getBlack() { return TEXT; }
    @Override protected ColorUIResource getWhite() { return FIELD; }
    @Override public ColorUIResource getFocusColor() { return ACCENT; }
    @Override public ColorUIResource getControl() { return SURFACE; }
    @Override public ColorUIResource getControlHighlight() { return OUTLINE; }
    @Override public ColorUIResource getControlDisabled() { return MUTED; }
    @Override public ColorUIResource getWindowBackground() { return BACKGROUND; }
}
