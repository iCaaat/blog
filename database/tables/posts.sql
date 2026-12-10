CREATE TABLE blog.posts (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    slug VARCHAR(160) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '文章固定链接标识',
    title VARCHAR(200) NOT NULL,
    category VARCHAR(80) NOT NULL,
    excerpt VARCHAR(500) NOT NULL,
    body_markdown MEDIUMTEXT NOT NULL,
    cover_url VARCHAR(512) DEFAULT NULL,
    cover_alt VARCHAR(255) DEFAULT NULL,
    status VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'draft',
    published_at DATETIME(3) DEFAULT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),
    UNIQUE KEY uk_posts_slug (slug),
    KEY idx_posts_publication (status, published_at DESC, id DESC),
    KEY idx_posts_category_publication (status, category, published_at DESC, id DESC),
    CONSTRAINT chk_posts_publication CHECK (
        (status = 'draft' AND published_at IS NULL)
        OR (status = 'published' AND published_at IS NOT NULL)
    )
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '博客文章';
