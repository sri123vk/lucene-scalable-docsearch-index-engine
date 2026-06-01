package com.ntern.search.indexing;

import java.io.Reader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.ntern.search.config.SearchProperties;
import com.ntern.search.metadata.IndexMetadataRepository;
import com.ntern.search.model.SourceDocument;
import com.ntern.search.storage.DocumentExtractor;
import org.apache.lucene.index.Term;
import org.springframework.stereotype.Service;

@Service
public class DocumentIndexService {

    private final ShardedLuceneIndex shardedIndex;
    private final DocumentExtractor extractor;
    private final SearchProperties properties;
    private final IndexMetadataRepository metadataRepository;
    private final LuceneDocumentMapper mapper = new LuceneDocumentMapper();

    public DocumentIndexService(
            ShardedLuceneIndex shardedIndex,
            DocumentExtractor extractor,
            SearchProperties properties,
            IndexMetadataRepository metadataRepository) {
        this.shardedIndex = shardedIndex;
        this.extractor = extractor;
        this.properties = properties;
        this.metadataRepository = metadataRepository;
    }

    public IndexingResult indexLocalFolder(Path root) {
        long start = System.currentTimeMillis();
        AtomicInteger indexed = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        List<Path> files = listFiles(root);
        ExecutorService executor = Executors.newFixedThreadPool(properties.getBatch().getThreads());

        for (Path file : files) {
            executor.submit(() -> {
                SourceDocument source = null;
                try {
                    source = extractor.extract(file);
                    recordSeen(source);
                    indexSourceDocument(source);
                    recordIndexed(source);
                    int currentCount = indexed.incrementAndGet();
                    if (currentCount % properties.getBatch().getCommitEveryDocuments() == 0) {
                        commit();
                    }
                    System.out.printf("Indexed %s (%d/%d)%n", file, currentCount, files.size());
                } catch (Exception e) {
                    failed.incrementAndGet();
                    recordFailureIfPossible(source, file, e);
                    System.err.printf("Failed indexing %s: %s%n", file, e.getMessage());
                } finally {
                    if (source != null) {
                        extractor.cleanup(source);
                    }
                }
            });
        }

        shutdownAndAwait(executor);
        commit();
        return new IndexingResult(indexed.get(), failed.get(), System.currentTimeMillis() - start);
    }

    public void deleteDocument(String docId) {
        deleteDocument(docId, true);
    }

    public void deleteDocument(String docId, boolean commitAfter) {
        try {
            LuceneShard shard = shardedIndex.route(docId);
            shard.writer().deleteDocuments(new Term("doc_id", docId));
            shard.markDirty();
            if (commitAfter) {
                commit();
            }
        } catch (IOException e) {
            throw new IndexingException("Failed deleting document " + docId, e);
        }
    }

    public void indexLocalFile(Path file) {
        indexLocalFile(file, true);
    }

    public void indexLocalFile(Path file, boolean commitAfter) {
        if (!Files.isRegularFile(file)) {
            throw new IndexingException(file + " is not a regular file");
        }
        SourceDocument source = null;
        try {
            source = extractor.extract(file);
            recordSeen(source);
            indexSourceDocument(source);
            recordIndexed(source);
            if (commitAfter) {
                commit();
            }
        } catch (IOException e) {
            recordFailureIfPossible(source, file, e);
            throw new IndexingException("Failed indexing " + file, e);
        } catch (RuntimeException e) {
            recordFailureIfPossible(source, file, e);
            throw e;
        } finally {
            if (source != null) {
                extractor.cleanup(source);
            }
        }
    }

    public List<Path> discoverLocalFiles(Path root) {
        return listFiles(root);
    }

    public void commitPending() {
        commit();
    }

    public String stableLocalId(Path path) {
        return path.toAbsolutePath().normalize().toString();
    }

    public int shardIdFor(String docId) {
        return shardedIndex.shardIdFor(docId);
    }

    private void indexSourceDocument(SourceDocument source) throws IOException {
        try (Reader bodyReader = Files.newBufferedReader(source.extractedTextPath(), StandardCharsets.UTF_8)) {
            LuceneShard shard = shardedIndex.route(source.id());
            shard.writer().updateDocument(new Term("doc_id", source.id()), mapper.toLuceneDocument(source, bodyReader));
            shard.markDirty();
        }
    }

    private List<Path> listFiles(Path root) {
        if (!Files.isDirectory(root)) {
            throw new IndexingException(root + " is not a directory");
        }
        try (var stream = Files.walk(root)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> !path.getFileName().toString().startsWith("."))
                    .toList();
        } catch (IOException e) {
            throw new IndexingException("Failed listing files under " + root, e);
        }
    }

    private void commit() {
        shardedIndex.commitDirty();
    }

    private void recordSeen(SourceDocument source) {
        metadataRepository.recordDocumentSeen(
                source.id(),
                source.sourceUri(),
                source.contentType(),
                shardedIndex.shardIdFor(source.id()));
    }

    private void recordIndexed(SourceDocument source) {
        metadataRepository.recordDocumentIndexed(
                source.id(),
                source.sourceUri(),
                source.contentType(),
                shardedIndex.shardIdFor(source.id()));
    }

    private void recordFailureIfPossible(SourceDocument source, Path file, Exception e) {
        String docId = source == null ? stableLocalId(file) : source.id();
        String sourceUri = source == null
                ? file.toAbsolutePath().normalize().toUri().toString()
                : source.sourceUri();
        String contentType = source == null ? null : source.contentType();
        metadataRepository.recordDocumentFailed(
                docId,
                sourceUri,
                contentType,
                shardedIndex.shardIdFor(docId),
                e.getMessage());
    }

    private void shutdownAndAwait(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(30, TimeUnit.MINUTES)) {
                executor.shutdownNow();
                throw new IndexingException("Indexing timed out");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IndexingException("Indexing interrupted", e);
        }
    }
}
