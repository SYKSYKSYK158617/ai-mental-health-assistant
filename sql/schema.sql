-- ============================================================================
-- AI Mental Health Assistant - MySQL schema
-- MySQL 8.0+ / utf8mb4
--
-- Tables (8):
--   user, emotion_diary, consultation_session, consultation_message,
--   knowledge_category, knowledge_article,
--   user_knowledge_base, user_knowledge_base_article
--
-- Foreign keys are intentionally omitted: the application validates ownership
-- in the service layer, and loose coupling keeps cleanup/vector maintenance
-- predictable. Indexes are created for the actual query patterns.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `mental_health_assistant`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE `mental_health_assistant`;

SET NAMES utf8mb4;

-- ----------------------------------------------------------------------------
-- 1. user
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `username`   VARCHAR(50)  NOT NULL COMMENT 'Login name (3-50, letters/digits/underscore)',
    `email`      VARCHAR(100) NOT NULL COMMENT 'Email, can also be used to log in',
    `phone`      VARCHAR(20)           DEFAULT NULL COMMENT 'Mobile phone',
    `password`   VARCHAR(255) NOT NULL COMMENT 'BCrypt hash',
    `nickname`   VARCHAR(50)           DEFAULT NULL COMMENT 'Display name',
    `avatar`     VARCHAR(255)          DEFAULT NULL COMMENT 'Avatar URL',
    `gender`     TINYINT               DEFAULT NULL COMMENT '0 unknown, 1 male, 2 female',
    `birthday`   DATE                  DEFAULT NULL COMMENT 'Date of birth',
    `user_type`  TINYINT      NOT NULL DEFAULT 1 COMMENT '1 user, 2 admin',
    `status`     TINYINT      NOT NULL DEFAULT 1 COMMENT '0 disabled, 1 normal',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_email` (`email`),
    KEY `idx_phone` (`phone`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Users';

-- ----------------------------------------------------------------------------
-- 2. emotion_diary
--    One entry per user per day (enforced by uk_user_diary_date).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `emotion_diary` (
    `id`                    BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `user_id`               BIGINT       NOT NULL COMMENT 'Owner user id',
    `diary_content`         TEXT         NOT NULL COMMENT 'Diary content',
    `diary_date`            DATE         NOT NULL COMMENT 'Diary date',
    `dominant_emotion`      VARCHAR(50)           DEFAULT NULL COMMENT 'Dominant emotion label',
    `emotion_triggers`      VARCHAR(255)          DEFAULT NULL COMMENT 'Emotion triggers',
    `mood_score`            TINYINT               DEFAULT NULL COMMENT 'Mood score, 1-10',
    `sleep_quality`         TINYINT               DEFAULT NULL COMMENT 'Sleep quality, 1-10',
    `stress_level`          TINYINT               DEFAULT NULL COMMENT 'Stress level, 1-10',
    `ai_emotion_analysis`   TEXT                  DEFAULT NULL COMMENT 'AI analysis result (JSON)',
    `ai_analysis_updated_at` DATETIME             DEFAULT NULL COMMENT 'Last AI analysis time',
    `created_at`            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_diary_date` (`user_id`, `diary_date`),
    KEY `idx_diary_date` (`diary_date`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Emotion diary';

-- ----------------------------------------------------------------------------
-- 3. consultation_session
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `consultation_session` (
    `id`                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `user_id`                 BIGINT       NOT NULL COMMENT 'Owner user id',
    `session_title`           VARCHAR(200)          DEFAULT NULL COMMENT 'Session title',
    `started_at`              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Session start time',
    `last_emotion_analysis`   TEXT                  DEFAULT NULL COMMENT 'Latest emotion analysis (JSON)',
    `last_emotion_updated_at` DATETIME              DEFAULT NULL COMMENT 'Latest emotion analysis time',
    PRIMARY KEY (`id`),
    KEY `idx_user_started` (`user_id`, `started_at`),
    KEY `idx_started_at` (`started_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Counseling sessions';

-- ----------------------------------------------------------------------------
-- 4. consultation_message
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `consultation_message` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `session_id`   BIGINT       NOT NULL COMMENT 'Session id',
    `sender_type`  TINYINT      NOT NULL COMMENT '1 user, 2 AI',
    `message_type` TINYINT      NOT NULL DEFAULT 1 COMMENT '1 text',
    `content`      TEXT         NOT NULL COMMENT 'Message content',
    `emotion_tag`  VARCHAR(50)           DEFAULT NULL COMMENT 'Emotion tag (user messages)',
    `ai_model`     VARCHAR(50)           DEFAULT NULL COMMENT 'Model name (AI messages)',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_session_created` (`session_id`, `created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Counseling messages';

-- ----------------------------------------------------------------------------
-- 5. knowledge_category
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `knowledge_category` (
    `id`            VARCHAR(64)  NOT NULL COMMENT 'Category id',
    `category_name` VARCHAR(100) NOT NULL COMMENT 'Category name',
    `description`   VARCHAR(500)          DEFAULT NULL COMMENT 'Description',
    `sort_order`    INT          NOT NULL DEFAULT 0 COMMENT 'Sort order',
    `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '0 disabled, 1 enabled',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_status_sort` (`status`, `sort_order`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Knowledge categories';

-- ----------------------------------------------------------------------------
-- 6. knowledge_article
--    id is a 32-char UUID generated by MyBatis-Plus (ASSIGN_UUID).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `knowledge_article` (
    `id`           VARCHAR(64)  NOT NULL COMMENT 'Article id (UUID)',
    `category_id`  VARCHAR(64)           DEFAULT NULL COMMENT 'Category id',
    `title`        VARCHAR(200) NOT NULL COMMENT 'Title',
    `summary`      VARCHAR(500)          DEFAULT NULL COMMENT 'Summary',
    `content`      LONGTEXT              DEFAULT NULL COMMENT 'Article body (markdown/plain text)',
    `cover_image`  VARCHAR(500)          DEFAULT NULL COMMENT 'Cover image URL',
    `tags`         VARCHAR(255)          DEFAULT NULL COMMENT 'Comma-separated tags',
    `author_id`    BIGINT                DEFAULT NULL COMMENT 'Author user id',
    `read_count`   INT          NOT NULL DEFAULT 0 COMMENT 'Read count',
    `status`       TINYINT      NOT NULL DEFAULT 0 COMMENT '0 draft, 1 published',
    `published_at` DATETIME              DEFAULT NULL COMMENT 'Publish time',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_category_id` (`category_id`),
    KEY `idx_author_id` (`author_id`),
    KEY `idx_status_published` (`status`, `published_at`),
    KEY `idx_read_count` (`read_count`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Knowledge articles';

-- ----------------------------------------------------------------------------
-- 7. user_knowledge_base
--    A user can own multiple personal knowledge bases. article_count is a
--    denormalized counter maintained when articles are added or removed.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_knowledge_base` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Knowledge base id',
    `user_id`       BIGINT       NOT NULL COMMENT 'Owner user id',
    `base_name`     VARCHAR(100) NOT NULL COMMENT 'Knowledge base name',
    `description`   VARCHAR(500)          DEFAULT NULL COMMENT 'Description',
    `article_count` INT          NOT NULL DEFAULT 0 COMMENT 'Number of articles',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'User knowledge bases';

-- ----------------------------------------------------------------------------
-- 8. user_knowledge_base_article
--    Many-to-many relation. A single article is vectorized once and shared by
--    every knowledge base that references it; this table is the reference
--    counter source used by vector cleanup.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_knowledge_base_article` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `base_id`    BIGINT      NOT NULL COMMENT 'Knowledge base id',
    `article_id` VARCHAR(64) NOT NULL COMMENT 'Article id (knowledge_article.id)',
    `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_base_article` (`base_id`, `article_id`),
    KEY `idx_article_id` (`article_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Knowledge base - article relation';
