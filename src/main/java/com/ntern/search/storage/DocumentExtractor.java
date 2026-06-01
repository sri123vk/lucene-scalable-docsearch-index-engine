package com.ntern.search.storage;

import java.io.InputStream;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import com.ntern.search.config.SearchProperties;
import com.ntern.search.model.SourceDocument;
import org.apache.tika.Tika;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.apache.tika.sax.WriteOutContentHandler;
import org.springframework.stereotype.Component;
import org.xml.sax.ContentHandler;

@Component
public class DocumentExtractor {

    private final Tika tika = new Tika();
    private final AutoDetectParser parser = new AutoDetectParser();
    private final SearchProperties properties;

    public DocumentExtractor(SearchProperties properties) {
        this.properties = properties;
    }

    public SourceDocument extract(Path path) {
        Path extractedTextPath = createTempTextPath(path);
        try (
                InputStream inputStream = Files.newInputStream(path);
                Writer writer = Files.newBufferedWriter(extractedTextPath, StandardCharsets.UTF_8)
        ) {
            Metadata metadata = new Metadata();
            ContentHandler handler = new BodyContentHandler(new WriteOutContentHandler(writer, -1));
            parser.parse(inputStream, handler, metadata, new ParseContext());

            String contentType = tika.detect(path);
            Instant lastModified = Files.getLastModifiedTime(path).toInstant();
            String sourceUri = path.toAbsolutePath().normalize().toUri().toString();

            Map<String, String> metadataMap = new HashMap<>();
            for (String name : metadata.names()) {
                metadataMap.put(name, metadata.get(name));
            }

            return new SourceDocument(
                    stableLocalId(path),
                    sourceUri,
                    path.getFileName().toString(),
                    contentType,
                    lastModified,
                    extractedTextPath,
                    metadataMap);
        } catch (Exception e) {
            deleteQuietly(extractedTextPath);
            throw new DocumentExtractionException("Failed to extract " + path, e);
        }
    }

    public void cleanup(SourceDocument document) {
        deleteQuietly(document.extractedTextPath());
    }

    private String stableLocalId(Path path) {
        return path.toAbsolutePath().normalize().toString();
    }

    private Path createTempTextPath(Path sourcePath) {
        try {
            Path tempDirectory = Path.of(properties.getExtractionTempPath());
            Files.createDirectories(tempDirectory);
            String safePrefix = sourcePath.getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
            if (safePrefix.length() < 3) {
                safePrefix = "doc_" + safePrefix;
            }
            return Files.createTempFile(tempDirectory, safePrefix + "-", ".txt");
        } catch (Exception e) {
            throw new DocumentExtractionException("Failed creating extraction temp file for " + sourcePath, e);
        }
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // Best-effort cleanup; stale temp files can be removed by the next maintenance run.
        }
    }
}
