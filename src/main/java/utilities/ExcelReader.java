package utilities;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

// Reads the first sheet of an .xlsx file, which is a zip of XML files, without an extra dependency
public final class ExcelReader {

    private ExcelReader() {
    }

    public static List<List<String>> readRows(Path file) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            List<String> sharedStrings = new ArrayList<>();
            if (zip.getEntry("xl/sharedStrings.xml") != null) {
                for (Element item : elements(parse(zip, "xl/sharedStrings.xml").getDocumentElement(), "si")) {
                    sharedStrings.add(item.getTextContent());
                }
            }

            List<List<String>> rows = new ArrayList<>();
            for (Element row : elements(parse(zip, "xl/worksheets/sheet1.xml").getDocumentElement(), "row")) {
                List<String> cells = new ArrayList<>();
                for (Element cell : elements(row, "c")) {
                    String value = cell.getTextContent();
                    cells.add("s".equals(cell.getAttribute("t"))
                            ? sharedStrings.get(Integer.parseInt(value)) : value);
                }
                rows.add(cells);
            }
            return rows;
        } catch (Exception e) {
            throw new IllegalStateException("Could not read the Excel file: " + file, e);
        }
    }

    private static Document parse(ZipFile zip, String entry) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        try (InputStream content = zip.getInputStream(zip.getEntry(entry))) {
            return factory.newDocumentBuilder().parse(content);
        }
    }

    private static List<Element> elements(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        List<Element> elements = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            elements.add((Element) nodes.item(i));
        }
        return elements;
    }
}
