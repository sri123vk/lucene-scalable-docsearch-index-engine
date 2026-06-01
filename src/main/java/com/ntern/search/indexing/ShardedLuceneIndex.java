package com.ntern.search.indexing;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import com.ntern.search.config.SearchProperties;
import jakarta.annotation.PreDestroy;
import org.apache.lucene.analysis.Analyzer;
import org.springframework.stereotype.Component;

@Component
public class ShardedLuceneIndex {

    private final List<LuceneShard> shards;

    public ShardedLuceneIndex(SearchProperties properties, Analyzer analyzer) {
        if (properties.getShardCount() < 1) {
            throw new IndexingException("search.shard-count must be at least 1");
        }
        Path root = Path.of(properties.getIndexPath());
        this.shards = IntStream.range(0, properties.getShardCount())
                .mapToObj(shardId -> createShard(shardId, root, analyzer))
                .toList();
    }

    public LuceneShard route(String docId) {
        return shards.get(shardIdFor(docId));
    }

    public int shardIdFor(String docId) {
        return Math.floorMod(docId.hashCode(), shards.size());
    }

    public List<LuceneShard> shards() {
        return shards;
    }

    public void commitAll() {
        for (LuceneShard shard : shards) {
            try {
                shard.commitAndRefresh();
            } catch (IOException e) {
                throw new IndexingException("Failed committing shard " + shard.shardId(), e);
            }
        }
    }

    public void commitDirty() {
        for (LuceneShard shard : shards) {
            try {
                shard.commitAndRefreshIfDirty();
            } catch (IOException e) {
                throw new IndexingException("Failed committing dirty shard " + shard.shardId(), e);
            }
        }
    }

    @PreDestroy
    public void close() {
        for (LuceneShard shard : shards) {
            try {
                shard.close();
            } catch (IOException e) {
                System.err.printf("Failed closing shard %d: %s%n", shard.shardId(), e.getMessage());
            }
        }
    }

    private LuceneShard createShard(int shardId, Path root, Analyzer analyzer) {
        try {
            return new LuceneShard(shardId, root.resolve("shard-" + shardId), analyzer);
        } catch (IOException e) {
            throw new IndexingException("Failed creating Lucene shard " + shardId, e);
        }
    }
}
