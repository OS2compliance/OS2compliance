-- Springes over hvor kommunen selv har oprettet værdien, så valglisten ikke får en dublet
INSERT INTO choice_values (identifier, caption, editable)
SELECT 'supervision-model-nis2-123456', 'NIS 2-tilsyn', true
FROM DUAL
WHERE NOT EXISTS (SELECT 1
                  FROM choice_values cv
                           JOIN choice_list_values clv ON clv.choice_value_id = cv.id
                           JOIN choice_lists cl ON cl.id = clv.choice_list_id
                  WHERE cl.identifier = 'supervision-model'
                    AND LOWER(cv.caption) = 'nis 2-tilsyn');

INSERT INTO choice_list_values (choice_list_id, choice_value_id)
SELECT cl.id, cv.id
FROM choice_lists cl
         JOIN choice_values cv ON cv.identifier = 'supervision-model-nis2-123456'
WHERE cl.identifier = 'supervision-model';
