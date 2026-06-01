package com.ntern.search.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "search")
public class SearchProperties {

    private String indexPath = "./data/lucene-index";
    private int shardCount = 8;
    private String extractionTempPath = "./data/extracted-text-temp";
    private Query query = new Query();
    private Batch batch = new Batch();
    private Streaming streaming = new Streaming();

    public String getIndexPath() {
        return indexPath;
    }

    public void setIndexPath(String indexPath) {
        this.indexPath = indexPath;
    }

    public int getShardCount() {
        return shardCount;
    }

    public void setShardCount(int shardCount) {
        this.shardCount = shardCount;
    }

    public String getExtractionTempPath() {
        return extractionTempPath;
    }

    public void setExtractionTempPath(String extractionTempPath) {
        this.extractionTempPath = extractionTempPath;
    }

    public Query getQuery() {
        return query;
    }

    public void setQuery(Query query) {
        this.query = query;
    }

    public Batch getBatch() {
        return batch;
    }

    public void setBatch(Batch batch) {
        this.batch = batch;
    }

    public Streaming getStreaming() {
        return streaming;
    }

    public void setStreaming(Streaming streaming) {
        this.streaming = streaming;
    }

    public static class Batch {
        private int threads = 4;
        private int commitEveryDocuments = 100;
        private int maxConcurrentJobs = 2;
        private int defaultPartitions = 16;

        public int getThreads() {
            return threads;
        }

        public void setThreads(int threads) {
            this.threads = threads;
        }

        public int getCommitEveryDocuments() {
            return commitEveryDocuments;
        }

        public void setCommitEveryDocuments(int commitEveryDocuments) {
            this.commitEveryDocuments = commitEveryDocuments;
        }

        public int getMaxConcurrentJobs() {
            return maxConcurrentJobs;
        }

        public void setMaxConcurrentJobs(int maxConcurrentJobs) {
            this.maxConcurrentJobs = maxConcurrentJobs;
        }

        public int getDefaultPartitions() {
            return defaultPartitions;
        }

        public void setDefaultPartitions(int defaultPartitions) {
            this.defaultPartitions = defaultPartitions;
        }
    }

    public static class Query {
        private int maxParallelShardSearches = 8;

        public int getMaxParallelShardSearches() {
            return maxParallelShardSearches;
        }

        public void setMaxParallelShardSearches(int maxParallelShardSearches) {
            this.maxParallelShardSearches = maxParallelShardSearches;
        }
    }

    public static class Streaming {
        private int workers = 2;
        private int queueCapacity = 1000;
        private int commitEveryEvents = 25;
        private int commitIntervalSeconds = 10;

        public int getWorkers() {
            return workers;
        }

        public void setWorkers(int workers) {
            this.workers = workers;
        }

        public int getQueueCapacity() {
            return queueCapacity;
        }

        public void setQueueCapacity(int queueCapacity) {
            this.queueCapacity = queueCapacity;
        }

        public int getCommitEveryEvents() {
            return commitEveryEvents;
        }

        public void setCommitEveryEvents(int commitEveryEvents) {
            this.commitEveryEvents = commitEveryEvents;
        }

        public int getCommitIntervalSeconds() {
            return commitIntervalSeconds;
        }

        public void setCommitIntervalSeconds(int commitIntervalSeconds) {
            this.commitIntervalSeconds = commitIntervalSeconds;
        }
    }
}
