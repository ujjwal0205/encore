-- =====================================================================
-- V1: Baseline. Encore ki pehli Flyway migration.
-- Koi business table nahi: ye sirf check karti hai ki migrations chal rahi hain.
-- RULE: chalne ke baad is file ko KABHI edit nahi karna. Nayi file banani hai.
-- =====================================================================

-- COMMENT ON: Postgres mein kisi object (schema, table, column) pe note lagata hai.
-- 'public' = Postgres ka default schema. Schema = tables ka folder.
COMMENT ON SCHEMA public IS 'Encore ticket booking schema, managed by Flyway';
