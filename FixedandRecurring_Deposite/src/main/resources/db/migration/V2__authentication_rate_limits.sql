CREATE TABLE authentication_rate_limits (
    bucket_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    window_start DATETIME(6) NOT NULL,
    attempts INT NOT NULL,
    PRIMARY KEY (bucket_key),
    INDEX idx_auth_rate_limit_window_start (window_start)
) ENGINE=InnoDB;
