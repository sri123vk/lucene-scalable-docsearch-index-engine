package com.ntern.search.indexing;

import java.io.Reader;

import com.ntern.search.model.SourceDocument;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.LongPoint;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexableField;

import static org.apache.lucene.document.Field.Store;

public class LuceneDocumentMapper {

    public Document toLuceneDocument(SourceDocument source, Reader bodyReader) {
        Document document = new Document();
        document.add(new StringField("doc_id", source.id(), Store.YES));
        document.add(new StringField("source_uri", source.sourceUri(), Store.YES));
        document.add(new StringField("file_name_exact", source.fileName(), Store.YES));
        document.add(new TextField("file_name", source.fileName(), Store.YES));
        document.add(new StringField("content_type", nullToUnknown(source.contentType()), Store.YES));
        document.add(new LongPoint("last_modified", source.lastModified().toEpochMilli()));
        document.add(new StoredField("last_modified_stored", source.lastModified().toEpochMilli()));
        document.add(new TextField("body", bodyReader));

        source.metadata().forEach((key, value) -> addMetadataField(document, key, value));
        return document;
    }

    private void addMetadataField(Document document, String key, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        String normalizedKey = key.toLowerCase().replaceAll("[^a-z0-9_]+", "_");
        IndexableField field = new StringField("meta_" + normalizedKey, value, Store.YES);
        document.add(field);
    }

    private String nullToUnknown(String value) {
        return value == null || value.isBlank() ? "application/octet-stream" : value;
    }
}
