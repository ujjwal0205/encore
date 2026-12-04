-- =====================================================================
-- V2: users table. Har registered user (customer, organizer, admin).
-- RULE: apply hone ke baad ye file kabhi edit nahi hogi. Badlav = nayi V3 file.
-- =====================================================================

Create Table users (
    id  UUID    PRIMARY KEY,
    email   VARCHAR(254)    NOT NULL,
    password_hash   VARCHAR(100)    NOT NULL,
    name    VARCHAR(100)    NOT NULL,
    role    VARCHAR(20)     NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,

    -- DB Khud galat role rokega, chahe koi seedha SQL se insert kare
    CONSTRAINT  ck_users_role   CHECK   (role IN('CUSTOMER' , 'ORGANIZER','ADMIN'))
);

CREATE UNIQUE INDEX uk_users_email_lower ON users (lower(email));
