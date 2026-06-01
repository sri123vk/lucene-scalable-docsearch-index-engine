package com.ntern.search.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.ntern.search.config.SearchProperties;
import com.ntern.search.indexing.LuceneShard;
import com.ntern.search.indexing.ShardedLuceneIndex;
import com.ntern.search.model.SearchHitDto;
import com.ntern.search.model.SearchResponseDto;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.queryparser.classic.MultiFieldQueryParser;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

@Service
public class LuceneSearchService {

    private final ShardedLuceneIndex shardedIndex;
    private final Analyzer analyzer;
    private final ExecutorService shardSearchExecutor;

    public LuceneSearchService(ShardedLuceneIndex shardedIndex, Analyzer analyzer, SearchProperties properties) {
        this.shardedIndex = shardedIndex;
        this.analyzer = analyzer;
        int threads = Math.max(1, properties.getQuery().getMaxParallelShardSearches());
        this.shardSearchExecutor = Executors.newFixedThreadPool(threads);
    }

    public SearchResponseDto search(String queryText, int limit) {
        try {
            MultiFieldQueryParser parser = new MultiFieldQueryParser(
                    new String[] {"file_name", "body"},
                    analyzer);
            Query query = parser.parse(queryText);
            int boundedLimit = Math.max(1, Math.min(limit, 100));
            List<SearchHitDto> hits = new ArrayList<>();
            int totalHits = 0;

            List<Future<ShardSearchResult>> futures = new ArrayList<>();
            for (LuceneShard shard : shardedIndex.shards()) {
                futures.add(shardSearchExecutor.submit(() -> searchShard(shard, query, boundedLimit)));
            }

            for (Future<ShardSearchResult> future : futures) {
                ShardSearchResult shardResult = future.get();
                totalHits += shardResult.totalHits();
                hits.addAll(shardResult.hits());
            }

            List<SearchHitDto> mergedHits = hits.stream()
                    .sorted(Comparator.comparing(SearchHitDto::score).reversed())
                    .limit(boundedLimit)
                    .toList();

            return new SearchResponseDto(queryText, totalHits, mergedHits);
        } catch (Exception e) {
            throw new SearchException("Failed searching for query: " + queryText, e);
        }
    }

    @PreDestroy
    public void stop() {
        shardSearchExecutor.shutdownNow();
    }

    private ShardSearchResult searchShard(LuceneShard shard, Query query, int limit) {
        IndexSearcher searcher = null;
        try {
            shard.refreshIfNeeded();
            searcher = shard.searcherManager().acquire();
            TopDocs topDocs = searcher.search(query, limit);

            List<SearchHitDto> hits = new ArrayList<>();
            for (ScoreDoc scoreDoc : topDocs.scoreDocs) {
                Document document = searcher.storedFields().document(scoreDoc.doc);
                hits.add(toHit(document, scoreDoc.score));
            }
            return new ShardSearchResult(Math.toIntExact(topDocs.totalHits.value), hits);
        } catch (Exception e) {
            throw new SearchException("Failed searching shard " + shard.shardId(), e);
        } finally {
            if (searcher != null) {
                try {
                    shard.searcherManager().release(searcher);
                } catch (Exception e) {
                    throw new SearchException("Failed releasing shard searcher " + shard.shardId(), e);
                }
            }
        }
    }

    private SearchHitDto toHit(Document document, float score) {
        return new SearchHitDto(
                document.get("doc_id"),
                document.get("file_name_exact"),
                document.get("source_uri"),
                document.get("content_type"),
                score,
                null);
    }

    private record ShardSearchResult(int totalHits, List<SearchHitDto> hits) {
    }
}
