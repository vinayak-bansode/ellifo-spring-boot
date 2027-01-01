package com.ellifo.backend.component;

import static org.assertj.core.api.Assertions.assertThat;

import com.ellifo.backend.service.LiveResourceService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

@EnabledIfSystemProperty(named = "pdf.render.test", matches = "true")
class LivePdfResourcesTest {
  @TempDir Path directory;

  @Test
  void sameRendererPicksUpChangedTemplateAndLinkedStylesheet() throws Exception {
    Path css = directory.resolve("static/assets/reports/report.css");
    Path html = directory.resolve("templates/pdf/fixture.html");
    Files.createDirectories(css.getParent());
    Files.createDirectories(html.getParent());
    Files.writeString(css, "@page { size: 200px 300px; margin: 0; }");
    Files.writeString(html, "<html><head><link rel='stylesheet' href='/assets/reports/report.css'></head><body>Original report</body></html>");
    Path image = directory.resolve("uploads/logo.png");
    Files.createDirectories(image.getParent());
    writeImage(image, java.awt.Color.RED);
    Files.writeString(html, Files.readString(html).replace("</body>",
        "<img src='/uploads/logo.png' style='position:absolute;left:0;top:40px;width:20px;height:20px'></body>"));
    var resources = new LiveResourceService(directory.toString());
    var renderer = new PdfComponent(resources);
    try {
      try (var pdf = Loader.loadPDF(renderer.generate(resources.readHtml("templates/pdf/fixture.html"), Map.of()))) {
        assertThat(new PDFTextStripper().getText(pdf)).contains("Original report");
        assertThat(pdf.getPage(0).getMediaBox().getWidth()).isBetween(149f, 151f);
        assertThat(new org.apache.pdfbox.rendering.PDFRenderer(pdf).renderImage(0).getRGB(5, 35))
            .isEqualTo(java.awt.Color.RED.getRGB());
      }
      Files.writeString(css, "@page { size: 400px 300px; margin: 0; }");
      writeImage(image, java.awt.Color.BLUE);
      Files.writeString(html, Files.readString(html).replace("Original report", "Updated report"));
      try (var pdf = Loader.loadPDF(renderer.generate(resources.readHtml("templates/pdf/fixture.html"), Map.of()))) {
        assertThat(new PDFTextStripper().getText(pdf)).contains("Updated report");
        assertThat(pdf.getPage(0).getMediaBox().getWidth()).isBetween(299f, 301f);
        assertThat(new org.apache.pdfbox.rendering.PDFRenderer(pdf).renderImage(0).getRGB(5, 35))
            .isEqualTo(java.awt.Color.BLUE.getRGB());
      }
    } finally {
      renderer.close();
    }
  }

  private void writeImage(Path path, java.awt.Color color) throws Exception {
    var image = new java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_RGB);
    for (int x = 0; x < 10; x++)
      for (int y = 0; y < 10; y++) image.setRGB(x, y, color.getRGB());
    javax.imageio.ImageIO.write(image, "png", path.toFile());
  }
}
