CREATE TABLE ownerApplications (
    applicationUuid VARCHAR(36) NOT NULL PRIMARY KEY,
    operatorUuid VARCHAR(36) NOT NULL UNIQUE,
    statusToken VARCHAR(36) NOT NULL,
    registrationType VARCHAR(20) NOT NULL,
    registrationNumber VARCHAR(10) NOT NULL,
    businessName VARCHAR(150) NOT NULL,
    representativeName VARCHAR(100) NOT NULL,
    openingDate DATE NOT NULL,
    fileUuids JSON NULL,
    approvalUuid VARCHAR(36) NULL,
    reasonCode VARCHAR(80) NULL,
    status VARCHAR(32) NOT NULL
);
