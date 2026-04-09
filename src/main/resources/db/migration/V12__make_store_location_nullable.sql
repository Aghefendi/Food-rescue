-- =============================================
-- V12: Make stores.location nullable
-- JPA Store entity does not map PostGIS geography column.
-- Location will be set via raw SQL after onboarding
-- until the entity gets a proper location field.
-- =============================================

ALTER TABLE stores ALTER COLUMN location DROP NOT NULL;
