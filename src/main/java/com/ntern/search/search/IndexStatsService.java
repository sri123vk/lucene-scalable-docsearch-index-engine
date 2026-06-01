package com.ntern.search.search;

import java.util.ArrayList;
import java.util.List;

import com.ntern.search.indexing.LuceneShard;
import com.ntern.search.indexing.ShardedLuceneIndex;
import com.ntern.search.model.IndexStatsDto;
import com.ntern.search.model.ShardStatsDto;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.search.IndexSearcher;
import org.springframework.stereotype.Service;

@Service
public class IndexStatsService {

    private final ShardedLuceneIndex shardedIndex;

    public IndexStatsService(ShardedLuceneIndex shardedIndex) {
        this.shardedIndex = shardedIndex;
    }

    public IndexStatsDto stats() {
        List<ShardStatsDto> shardStats = new ArrayList<>();
        int maxDoc = 0;
        int liveDocs = 0;
        int deletedDocs = 0;
        int leafSegments = 0;

        for (LuceneShard shard : shardedIndex.shards()) {
            ShardStatsDto stats = shardStats(shard);
            shardStats.add(stats);
            maxDoc += stats.maxDoc();
            liveDocs += stats.liveDocs();
            deletedDocs += stats.deletedDocs();
            leafSegments += stats.leafSegments();
        }

        return new IndexStatsDto(
                maxDoc,
                liveDocs,
                deletedDocs,
                leafSegments,
                shardStats.size(),
                shardStats);
    }

    private ShardStatsDto shardStats(LuceneShard shard) {
        IndexSearcher searcher = null;
        try {
            shard.refreshIfNeeded();
            searcher = shard.searcherManager().acquire();
            IndexReader reader = searcher.getIndexReader();
            return new ShardStatsDto(
                    shard.shardId(),
                    reader.maxDoc(),
                    reader.numDocs(),
                    reader.numDeletedDocs(),
                    reader.leaves().size());
        } catch (Exception e) {
            throw new SearchException("Failed reading index stats", e);
        } finally {
            if (searcher != null) {
                try {
                    shard.searcherManager().release(searcher);
                } catch (Exception e) {
                    throw new SearchException("Failed releasing stats searcher", e);
                }
            }
        }
    }
}
