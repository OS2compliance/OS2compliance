INSERT INTO choice_lists (identifier, name, multi_select, customizable)
VALUES ('asset-category', 'Kategori af aktiv', 0, 1);

SET @choice_list_id = LAST_INSERT_ID();

INSERT INTO choice_values (identifier, caption, editable) VALUES
                                                              ('asset-category-green-123456', 'Grøn', false),
                                                              ('asset-category-yellow-123456', 'Gul', false),
                                                              ('asset-category-red-123456', 'Rød', false),
                                                              ('asset-category-white-123456', 'Hvid', false);

INSERT INTO choice_list_values (choice_list_id, choice_value_id)
SELECT @choice_list_id, id FROM choice_values
WHERE identifier IN (
                     'asset-category-green-123456',
                     'asset-category-yellow-123456',
                     'asset-category-red-123456',
                     'asset-category-white-123456'
    );

ALTER TABLE assets ADD COLUMN new_asset_category BIGINT NULL;

UPDATE assets a
    JOIN choice_values cv ON cv.identifier = CASE a.asset_category
    WHEN 'GREEN' THEN 'asset-category-green-123456'
    WHEN 'YELLOW' THEN 'asset-category-yellow-123456'
    WHEN 'RED' THEN 'asset-category-red-123456'
    WHEN 'WHITE' THEN 'asset-category-white-123456'
END
SET a.new_asset_category = cv.id;

ALTER TABLE assets DROP COLUMN asset_category;
ALTER TABLE assets CHANGE COLUMN new_asset_category asset_category BIGINT NULL;

ALTER TABLE assets ADD CONSTRAINT fk_assets_asset_category
    FOREIGN KEY (asset_category) REFERENCES choice_values (id);

ALTER TABLE assets_aud ADD COLUMN new_asset_category BIGINT NULL;

UPDATE assets_aud a
    JOIN choice_values cv ON cv.identifier = CASE a.asset_category
    WHEN 'GREEN' THEN 'asset-category-green-123456'
    WHEN 'YELLOW' THEN 'asset-category-yellow-123456'
    WHEN 'RED' THEN 'asset-category-red-123456'
    WHEN 'WHITE' THEN 'asset-category-white-123456'
END
SET a.new_asset_category = cv.id;

ALTER TABLE assets_aud DROP COLUMN asset_category;
ALTER TABLE assets_aud CHANGE COLUMN new_asset_category asset_category BIGINT NULL;