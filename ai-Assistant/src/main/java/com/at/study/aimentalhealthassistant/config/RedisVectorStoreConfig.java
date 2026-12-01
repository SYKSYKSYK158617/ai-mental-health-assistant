package com.at.study.aimentalhealthassistant.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.jedis.JedisConnectionFactory;
import redis.clients.jedis.JedisPooled;
import redis.clients.jedis.search.Schema;

import java.util.List;

@Configuration
public class RedisVectorStoreConfig {

    @Bean
    public RedisVectorStore redisVectorStore(JedisConnectionFactory jedisConnectionFactory,
                                              EmbeddingModel embeddingModel) {
        // RedisVectorStore.builder 需要 JedisPooled 而非 JedisConnectionFactory
        RedisStandaloneConfiguration config = jedisConnectionFactory.getStandaloneConfiguration();
        String host = config.getHostName();
        int port = config.getPort();
        String password = config.getPassword().isPresent() ? new String(config.getPassword().get()) : null;

        JedisPooled jedisPooled = (password != null)
                ? new JedisPooled(host, port, null, password)
                : new JedisPooled(host, port);

        return RedisVectorStore.builder(jedisPooled, embeddingModel)
                .indexName("mental-health-vectorstore")
                .prefix("embedding:")
                .initializeSchema(true)
                .metadataFields(List.of(
                        new RedisVectorStore.MetadataField("articleId", Schema.FieldType.TAG),
                        new RedisVectorStore.MetadataField("Name", Schema.FieldType.TEXT)
                ))
                .build();
    }
}
