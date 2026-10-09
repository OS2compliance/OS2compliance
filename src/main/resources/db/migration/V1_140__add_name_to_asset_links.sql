ALTER TABLE assets_product_links ADD COLUMN name VARCHAR(255) DEFAULT NULL;

ALTER TABLE assets ADD COLUMN emergency_plan_link_name VARCHAR(255) DEFAULT NULL;
ALTER TABLE assets ADD COLUMN re_establishment_plan_link_name VARCHAR(255) DEFAULT NULL;
ALTER TABLE assets ADD COLUMN data_processing_agreement_link_name VARCHAR(255) DEFAULT NULL;

ALTER TABLE assets_aud ADD COLUMN emergency_plan_link_name VARCHAR(255) DEFAULT NULL;
ALTER TABLE assets_aud ADD COLUMN re_establishment_plan_link_name VARCHAR(255) DEFAULT NULL;
ALTER TABLE assets_aud ADD COLUMN data_processing_agreement_link_name VARCHAR(255) DEFAULT NULL;
