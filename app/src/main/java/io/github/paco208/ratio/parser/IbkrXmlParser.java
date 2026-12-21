package io.github.paco208.ratio.parser;

import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

/**
 * Reads an IBKR Flex Query statement in XML with the sections AccountInformation, SecuritiesInfo,
 * Trades, CashTransactions and CorporateActions. SAX is used because it reports line numbers for
 * napake.log and works the same on the JVM and on Android. Which rows are kept is decided by
 * {@link FlexStatementBuilder}.
 */
public final class IbkrXmlParser {

    /**
     * @throws StatementFormatException if the file is empty, not well-formed XML or not a Flex Query statement
     */
    public ParsedStatement parse(byte[] content) throws StatementFormatException {
        if (new String(content, StandardCharsets.UTF_8).trim().isEmpty()) {
            throw new StatementFormatException("Datoteka je prazna");
        }
        Handler handler = new Handler();
        try {
            newParser().parse(new InputSource(new ByteArrayInputStream(content)), handler);
        } catch (SAXParseException e) {
            throw new StatementFormatException("Datoteka ni veljaven XML: " + e.getMessage(),
                    e.getLineNumber() > 0 ? e.getLineNumber() : null, e);
        } catch (NotFlexException e) {
            throw new StatementFormatException("Datoteka ni Flex Query izpisek (korenski element je "
                    + e.getMessage() + ")");
        } catch (SAXException | IOException e) {
            throw new StatementFormatException("Datoteke ni mogoče prebrati: " + e.getMessage(), null, e);
        }
        if (!handler.builder.sawStatement()) {
            throw new StatementFormatException("V datoteki ni nobenega izpiska (FlexStatement)");
        }
        return handler.builder.result();
    }

    private static SAXParser newParser() throws StatementFormatException {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            // Statements never need a DTD; refusing it blocks external entity tricks.
            trySetFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
            trySetFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
            trySetFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
            return factory.newSAXParser();
        } catch (ParserConfigurationException | SAXException e) {
            throw new StatementFormatException("Bralnika XML ni mogoče pripraviti", null, e);
        }
    }

    private static void trySetFeature(SAXParserFactory factory, String feature, boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (Exception ignored) {
            // Not every platform parser knows every feature (Android's does not know all of them).
        }
    }

    /** Thrown from the handler when the root element is not FlexQueryResponse. */
    private static final class NotFlexException extends SAXException {
        NotFlexException(String root) {
            super(root);
        }
    }

    private static final class Handler extends DefaultHandler {

        final FlexStatementBuilder builder = new FlexStatementBuilder();
        private final List<String> path = new ArrayList<>();
        private Locator locator;
        private boolean rootChecked;

        @Override
        public void setDocumentLocator(Locator locator) {
            this.locator = locator;
        }

        @Override
        public void startElement(String uri, String localName, String name, Attributes attrs) throws SAXException {
            if (!rootChecked) {
                rootChecked = true;
                if (!"FlexQueryResponse".equals(name)) {
                    throw new NotFlexException(name);
                }
            }
            String parent = path.isEmpty() ? "" : path.get(path.size() - 1);
            path.add(name);
            FlexStatementBuilder.FlexRow row = attrs::getValue;
            Integer line = line();
            switch (name) {
                case "FlexStatement":
                    builder.startStatement(row, line);
                    break;
                case "AccountInformation":
                    builder.accountInformation(row, line);
                    break;
                case "SecurityInfo":
                    if ("SecuritiesInfo".equals(parent)) {
                        builder.security(row, line);
                    }
                    break;
                case "Trade":
                    if ("Trades".equals(parent) && builder.inStatement()) {
                        builder.trade(row, line);
                    }
                    break;
                case "CashTransaction":
                    if ("CashTransactions".equals(parent) && builder.inStatement()) {
                        builder.cashTransaction(row, line);
                    }
                    break;
                case "CorporateAction":
                    if ("CorporateActions".equals(parent) && builder.inStatement()) {
                        builder.corporateAction(row, line);
                    }
                    break;
                default:
                    break;
            }
        }

        @Override
        public void endElement(String uri, String localName, String name) {
            path.remove(path.size() - 1);
            if ("FlexStatement".equals(name)) {
                builder.endStatement();
            }
        }

        private Integer line() {
            return locator == null || locator.getLineNumber() <= 0 ? null : locator.getLineNumber();
        }
    }
}
