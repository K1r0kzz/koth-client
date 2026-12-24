package dev.koth.visuals.hud.music.lyrics;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.io.StringReader;
import java.util.Locale;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

final class TtmlParser {
   private TtmlParser() {
   }

   static Lyrics parse(String text) {
      if (text.isBlank()) {
         return Lyrics.NONE;
      } else {
         try {
            DocumentBuilderFactory newInstance = DocumentBuilderFactory.newInstance();
            newInstance.setNamespaceAware(true);
            newInstance.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
            newInstance.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            newInstance.setFeature("http://xml.org/sax/features/external-general-entities", false);
            newInstance.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            newInstance.setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "");
            newInstance.setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "");
            newInstance.setXIncludeAware(false);
            newInstance.setExpandEntityReferences(false);
            DocumentBuilder newDocumentBuilder = newInstance.newDocumentBuilder();
            newDocumentBuilder.setErrorHandler(new DefaultHandler() {
               @Override
               public void fatalError(SAXParseException saxParseException) throws SAXParseException {
                  throw saxParseException;
               }
            });
            Document document = newDocumentBuilder.parse(new InputSource(new StringReader(text)));
            NodeList elementsByTagNameNS = document.getElementsByTagNameNS("*", "p");
            StringBuilder builder = new StringBuilder();

            for (int i = 0; i < elementsByTagNameNS.getLength(); i++) {
               Element parent = (Element)elementsByTagNameNS.item(i);
               long beginMs = time(parent.getAttribute("begin"));
               if (beginMs >= 0L && !excluded(parent)) {
                  builder.append(stamp(beginMs, '[', ']')).append(stamp(beginMs, '<', '>'));
                  append(parent, builder, beginMs);
                  builder.append('\n');
               }
            }

            return ClientBridge.lrcParserParse(builder.toString());
         } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid TTML lyrics");
         }
      }
   }

   private static boolean excluded(Element parent) {
      for (int i = 0; i < parent.getAttributes().getLength(); i++) {
         Node node = parent.getAttributes().item(i);
         if ("role".equals(node.getLocalName())) {
            String nodeValue = node.getNodeValue();
            return nodeValue.equals("x-translation") || nodeValue.equals("x-roman") || nodeValue.equals("x-bg");
         }
      }

      return false;
   }

   private static void append(Node parent, StringBuilder builder, long startTime) {
      for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
         if (child instanceof Element element) {
            if (!excluded(element)) {
               long childTime = time(element.getAttribute("begin"));
               if (childTime >= startTime) {
                  builder.append(stamp(childTime, '<', '>'));
               }

               if ("br".equals(element.getLocalName())) {
                  builder.append(' ');
               } else {
                  append(element, builder, startTime);
               }
            }
         } else if (child.getNodeType() == 3 || child.getNodeType() == 4) {
            builder.append(child.getNodeValue().replaceAll("\\s+", " "));
         }
      }
   }

   static long time(String attribute) {
      try {
         String strip = attribute.strip();
         double seconds;
         if (strip.endsWith("ms")) {
            seconds = Double.parseDouble(strip.substring(0, strip.length() - 2)) / 1000.0;
         } else {
            if (strip.endsWith("s")) {
               strip = strip.substring(0, strip.length() - 1);
            }

            String[] split = strip.split(":", -1);
            if (split.length > 3) {
               return -1L;
            }

            seconds = 0.0;

            for (String part : split) {
               double component = Double.parseDouble(part);
               if (component < 0.0) {
                  return -1L;
               }

               seconds = seconds * 60.0 + component;
            }
         }

         return Double.isFinite(seconds) && seconds >= 0.0 && seconds <= 86400.0 ? Math.round(seconds * 1000.0) : -1L;
      } catch (NumberFormatException numberFormatException) {
         return -1L;
      }
   }

   private static String stamp(long millis, char open, char close) {
      return String.format(Locale.ROOT, "%c%02d:%02d.%03d%c", open, millis / 60000L, millis / 1000L % 60L, millis % 1000L, close);
   }
}
