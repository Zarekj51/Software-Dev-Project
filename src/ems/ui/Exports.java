package ems.ui;

import java.awt.Component;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

final class Exports {
    private Exports() {}

    static Path choose(Component parent, String filename) {
        JFileChooser chooser = new JFileChooser();
        Path downloads = Path.of(System.getProperty("user.home"), "Downloads");
        if (Files.isDirectory(downloads)) chooser.setCurrentDirectory(downloads.toFile());
        String extension = filename.substring(filename.lastIndexOf('.'));
        boolean pdf = extension.equals(".pdf");
        chooser.setDialogTitle(pdf ? "Save Pay Statement" : filename.startsWith("salary-")
                ? "Save Salary Increase Results" : "Save HR Report");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(pdf ? "PDF document" : "CSV file", extension.substring(1)));
        chooser.setSelectedFile(chooser.getCurrentDirectory().toPath().resolve(filename).toFile());
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
        Path path = chooser.getSelectedFile().toPath();
        if (!path.toString().toLowerCase(java.util.Locale.ROOT).endsWith(extension)) {
            path = path.resolveSibling(path.getFileName() + extension);
        }
        if (Files.exists(path) && JOptionPane.showConfirmDialog(parent,
                "Replace " + path.getFileName() + "?", "Replace file", JOptionPane.OK_CANCEL_OPTION)
                != JOptionPane.OK_OPTION) return null;
        return path;
    }

    static void csv(Path path, String[] headers, List<Object[]> rows) throws IOException {
        StringBuilder csv = new StringBuilder(csvRow(headers));
        for (Object[] row : rows) csv.append(csvRow(row));
        Files.writeString(path, csv, StandardCharsets.UTF_8);
    }

    private static String csvRow(Object[] cells) {
        return Arrays.stream(cells).map(cell -> {
            String value = cell == null ? "" : cell.toString();
            // Text from employee records must stay text in spreadsheet applications.
            if (cell instanceof String && value.stripLeading().matches("(?s)^[=+@\\-].*")) value = "'" + value;
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }).collect(Collectors.joining(",", "", "\r\n"));
    }

    static void payPdf(Path path, List<String> lines) throws IOException {
        // A single-page PDF with built-in Helvetica. Pay amounts and dates use ASCII.
        StringBuilder stream = new StringBuilder("BT /F1 19 Tf 48 744 Td ");
        for (int i = 0; i < lines.size(); i++) {
            if (i == 1) stream.append("/F1 12 Tf ");
            if (i > 0) stream.append("0 -26 Td ");
            String line = lines.get(i).replaceAll("[^\\x20-\\x7e]", "?")
                    .replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
            stream.append('(').append(line).append(") Tj ");
        }
        stream.append("ET");
        List<String> objects = List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
                "<< /Length " + stream.length() + " >>\nstream\n" + stream + "\nendstream");
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        write(pdf, "%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(pdf.size());
            write(pdf, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
        }
        int xref = pdf.size();
        write(pdf, "xref\n0 6\n0000000000 65535 f \n");
        for (int offset : offsets) write(pdf, String.format(java.util.Locale.ROOT, "%010d 00000 n \n", offset));
        write(pdf, "trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        Files.write(path, pdf.toByteArray());
    }

    private static void write(ByteArrayOutputStream stream, String data) {
        stream.writeBytes(data.getBytes(StandardCharsets.US_ASCII));
    }
}
