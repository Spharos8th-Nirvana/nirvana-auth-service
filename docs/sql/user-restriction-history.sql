CREATE TABLE IF NOT EXISTS userRestrictionHistory (
    id BIGINT NOT NULL AUTO_INCREMENT,
    userUuid CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    adminUuid CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    previousStatus ENUM('ACTIVE', 'SUSPENDED') NOT NULL,
    nextStatus ENUM('ACTIVE', 'SUSPENDED') NOT NULL,
    reason VARCHAR(255) NULL,
    memo VARCHAR(1000) NULL,
    createdAt DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY IX_userRestrictionHistory_user_createdAt (userUuid, createdAt),
    CONSTRAINT CK_userRestrictionHistory_transition CHECK (previousStatus <> nextStatus),
    CONSTRAINT CK_userRestrictionHistory_reason CHECK (nextStatus <> 'SUSPENDED' OR reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
