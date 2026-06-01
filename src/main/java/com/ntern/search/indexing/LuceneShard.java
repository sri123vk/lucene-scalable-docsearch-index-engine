package com.ntern.search.indexing;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.search.SearcherFactory;
import org.apache.lucene.search.SearcherManager;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;

public class LuceneShard implements Closeable {

    private final int shardId;
    private final Directory directory;
    private final IndexWriter writer;
    private final SearcherManager searcherManager;
    private final AtomicBoolean dirty = new AtomicBoolean();

    public LuceneShard(int shardId, Path path, Analyzer analyzer) throws IOException {
        this.shardId = shardId;
        Files.createDirectories(path);
        this.directory = FSDirectory.open(path);
        IndexWriterConfig config = new IndexWriterConfig(analyzer);
        config.setOpenMode(IndexWriterConfig.OpenMode.CREATE_OR_APPEND);
        this.writer = new IndexWriter(directory, config);
        this.searcherManager = new SearcherManager(writer, new SearcherFactory());
    }

    public int shardId() {
        return shardId;
    }

    public IndexWriter writer() {
        return writer;
    }

    public SearcherManager searcherManager() {
        return searcherManager;
    }

    public synchronized void commitAndRefresh() throws IOException {
        writer.commit();
        searcherManager.maybeRefreshBlocking();
        dirty.set(false);
    }

    public synchronized void commitAndRefreshIfDirty() throws IOException {
        if (dirty.get()) {
            commitAndRefresh();
        }
    }

    public void refreshIfNeeded() throws IOException {
        searcherManager.maybeRefresh();
    }

    public void markDirty() {
        dirty.set(true);
    }

    @Override
    public void close() throws IOException {
        searcherManager.close();
        writer.close();
        directory.close();
    }
}
