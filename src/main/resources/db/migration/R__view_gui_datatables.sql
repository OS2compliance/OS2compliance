CREATE OR REPLACE VIEW view_gridjs_suppliers AS
SELECT s.id,
       TRIM(s.name)                                                         AS name,
       COALESCE(solutions.solution_count, 0)                                AS solution_count,
       s.updated_at                                                         AS updated,
       s.status,
       s.localized_enums,
       (SELECT MAX(ao.creation_date)
        FROM assets a
                 LEFT JOIN assets_oversight ao ON ao.asset_id = a.id
        WHERE a.supplier_id = s.id)                                         AS last_oversight_date,
       prop.prop_value                                                      AS kitos_uuid,
       (SELECT COUNT(1) FROM assets a WHERE a.supplier_id = s.id AND a.deleted = false) AS primary_asset_count,
       COALESCE(secondary.secondary_asset_count, 0)                         AS secondary_asset_count,
       GROUP_CONCAT(COALESCE(tg.value, '') ORDER BY tg.value SEPARATOR ',') AS tag_names,
       GROUP_CONCAT(COALESCE(tg.id, '') ORDER BY tg.value SEPARATOR ',')    AS tag_ids,
       s.responsible_uuid,
       s.country
FROM suppliers s
         LEFT JOIN properties prop ON prop.entity_id = s.id AND prop.prop_key = 'kitos_uuid'
         LEFT JOIN supplier_tag rt ON rt.supplier_id = s.id
         LEFT JOIN tags tg ON rt.tag_id = tg.id
         -- counted once for all suppliers; a per-supplier OR EXISTS over relations got a plan that scanned relations per asset
         LEFT JOIN (SELECT pairs.supplier_id, COUNT(DISTINCT pairs.asset_id) AS solution_count
                    FROM (SELECT a.supplier_id, a.id AS asset_id
                          FROM assets a
                          WHERE a.supplier_id IS NOT NULL
                          UNION ALL
                          SELECT rel.relation_b_id, rel.relation_a_id
                          FROM relations rel
                          WHERE rel.relation_a_type = 'ASSET' AND rel.relation_b_type = 'SUPPLIER'
                          UNION ALL
                          SELECT rel.relation_a_id, rel.relation_b_id
                          FROM relations rel
                          WHERE rel.relation_a_type = 'SUPPLIER' AND rel.relation_b_type = 'ASSET') pairs
                             JOIN assets a ON a.id = pairs.asset_id AND a.deleted = false
                    GROUP BY pairs.supplier_id) solutions ON solutions.supplier_id = s.id
         LEFT JOIN (SELECT sides.supplier_id, COUNT(1) AS secondary_asset_count
                    FROM (SELECT rel.relation_b_id AS supplier_id
                          FROM relations rel
                          WHERE rel.relation_a_type = 'ASSET' AND rel.relation_b_type = 'SUPPLIER'
                          UNION ALL
                          SELECT rel.relation_a_id
                          FROM relations rel
                          WHERE rel.relation_a_type = 'SUPPLIER' AND rel.relation_b_type = 'ASSET') sides
                    GROUP BY sides.supplier_id) secondary ON secondary.supplier_id = s.id
WHERE s.deleted = false
GROUP BY s.id;

CREATE OR REPLACE VIEW view_gridjs_tasks AS
SELECT t.id,
       t.name,
       t.task_type,
       GROUP_CONCAT(DISTINCT tru.user_uuid SEPARATOR ',') as responsible_uuid,
       GROUP_CONCAT(DISTINCT u.name SEPARATOR ', ') as responsible_names,
       t.responsible_ou_uuid,
       t.next_deadline,
       t.repetition,
       t.include_in_report,
       t.in_progress,
       t.start_date,
       t.in_progress_note,
       (CASE
            WHEN t.repetition = 'NONE' THEN 11
            WHEN t.repetition = 'WEEKLY' THEN 1
            WHEN t.repetition = 'MONTHLY' THEN 2
            WHEN t.repetition = 'EVERY_2_MONTHS' THEN 3
            WHEN t.repetition IN ('QUARTERLY', 'EVERY_3_MONTHS') THEN 4
            WHEN t.repetition = 'EVERY_4_MONTHS' THEN 5
            WHEN t.repetition = 'HALF_YEARLY' THEN 6
            WHEN t.repetition = 'YEARLY' THEN 7
            WHEN t.repetition = 'EVERY_SECOND_YEAR' THEN 8
            WHEN t.repetition = 'EVERY_THIRD_YEAR' THEN 9
            WHEN t.repetition = 'EVERY_FOURTH_YEAR' THEN 10
           END)                                                                        as repetition_order,
       cv_result.caption                                                               as result,
       cv_result.id                                                                    as task_result_order,
       COALESCE(`ts`.`id` is not null and (`t`.`task_type` = 'TASK' or `t`.`repetition` = 'NONE'), false) as `completed`,
       CASE
           WHEN COALESCE(`ts`.`id` is not null and (`t`.`task_type` = 'TASK' or `t`.`repetition` = 'NONE'), false) = true THEN 'COMPLETED'
           WHEN t.in_progress = true THEN 'IN_PROGRESS'
           WHEN t.next_deadline IS NULL THEN NULL
           WHEN t.next_deadline >= CURRENT_DATE() THEN 'FUTURE'
           ELSE 'EXCEEDED'
       END as task_deadline_status,
       ts.completed                                                                    as last_completion_date,
       concat(COALESCE(t.localized_enums, ''), ' ', COALESCE(ts.localized_enums, ' ')) as localized_enums,
       GROUP_CONCAT(DISTINCT COALESCE(tg.value, '') ORDER BY tg.value SEPARATOR ',') AS tag_names,
       GROUP_CONCAT(DISTINCT COALESCE(tg.id, '')   ORDER BY tg.value SEPARATOR ',') AS tag_ids,
       GROUP_CONCAT(DISTINCT
                    CASE
                        WHEN rel.relation_a_type = 'TASK' THEN CONCAT(rel.relation_b_type, ':', rel.relation_b_id, ':', rel.relation_b_name)
                        WHEN rel.relation_b_type = 'TASK' THEN CONCAT(rel.relation_a_type, ':', rel.relation_a_id, ':', rel.relation_a_name)
                        END
                    ORDER BY
                    CASE
                        WHEN rel.relation_a_type = 'TASK' THEN rel.relation_b_name
                        WHEN rel.relation_b_type = 'TASK' THEN rel.relation_a_name
                        END ASC
                    SEPARATOR '||'
       )                                                                             AS related_entities
FROM tasks t
    LEFT JOIN task_responsible_users tru ON tru.task_id = t.id
    LEFT JOIN users u ON u.uuid = tru.user_uuid
    LEFT JOIN task_logs ts on ts.task_id = t.id
    LEFT JOIN choice_values cv_result ON cv_result.id = ts.task_result
    LEFT JOIN task_tag rt on rt.task_id = t.id
    LEFT JOIN tags tg on rt.tag_id = tg.id
    LEFT JOIN relations rel ON (rel.relation_a_id = t.id AND rel.relation_a_type = 'TASK')
                            OR (rel.relation_b_id = t.id AND rel.relation_b_type = 'TASK')
WHERE t.deleted = false
  AND (ts.id IS NULL OR ts.id = (SELECT MAX(id) FROM task_logs WHERE task_id = t.id))
GROUP BY t.id;

CREATE OR REPLACE VIEW view_gridjs_registers AS
SELECT r.id,
       r.name,
       GROUP_CONCAT(DISTINCT u.name SEPARATOR ', ')                                   as responsible_user_names,
       GROUP_CONCAT(DISTINCT u.uuid SEPARATOR ',')                                    as responsible_user_uuids,
       GROUP_CONCAT(DISTINCT cru.uuid SEPARATOR ',')                                  as custom_responsible_user_uuids,
       GROUP_CONCAT(DISTINCT ou.name SEPARATOR ', ')                                  as responsible_ou_names,
       GROUP_CONCAT(DISTINCT d.name SEPARATOR ', ')                                   as department_names,
       r.updated_at,
       ca.assessment                                                                  as consequence,
       (CASE
            WHEN ca.assessment = 'GREEN' THEN 1
            WHEN ca.assessment = 'LIGHT_GREEN' THEN 2
            WHEN ca.assessment = 'YELLOW' THEN 3
            WHEN ca.assessment = 'ORANGE' THEN 4
            WHEN ca.assessment = 'RED' THEN 5
           END)                                                                       as consequence_order,
       ta.assessment                                                                  as risk,
       (CASE
            WHEN ta.assessment = 'GREEN' THEN 1
            WHEN ta.assessment = 'LIGHT_GREEN' THEN 2
            WHEN ta.assessment = 'YELLOW' THEN 3
            WHEN ta.assessment = 'ORANGE' THEN 4
            WHEN ta.assessment = 'RED' THEN 5
           END)                                                                       as risk_order,
       concat(COALESCE(r.localized_enums, ''), ' ', COALESCE(ta.localized_enums, '')) as localized_enums,
       cv_status.caption                                                              as status,
       cv_status.id                                                                   as status_order,
       -- one lookup per side so each uses its index; <> r.id keeps a self-relation counted once
       (SELECT COUNT(rel.id)
        FROM relations rel
        WHERE rel.relation_a_id = r.id
          AND (rel.relation_a_type = 'ASSET' OR rel.relation_b_type = 'ASSET'))
       + (SELECT COUNT(rel.id)
          FROM relations rel
          WHERE rel.relation_b_id = r.id
            AND rel.relation_a_id <> r.id
            AND (rel.relation_a_type = 'ASSET' OR rel.relation_b_type = 'ASSET'))      AS asset_count,
       pr.prop_value                                                                  as asset_assessment,
       (CASE
            WHEN pr.prop_value = 'GREEN' THEN 1
            WHEN pr.prop_value = 'LIGHT_GREEN' THEN 2
            WHEN pr.prop_value = 'YELLOW' THEN 3
            WHEN pr.prop_value = 'ORANGE' THEN 4
            WHEN pr.prop_value = 'RED' THEN 5
           END)                                                                       as asset_assessment_order,
       (SELECT GROUP_CONCAT(tg.value ORDER BY tg.value SEPARATOR ',')
        FROM register_tag rt JOIN tags tg ON rt.tag_id = tg.id
        WHERE rt.register_id = r.id)                                                  AS tag_names,
       (SELECT GROUP_CONCAT(tg.id ORDER BY tg.value SEPARATOR ',')
        FROM register_tag rt JOIN tags tg ON rt.tag_id = tg.id
        WHERE rt.register_id = r.id)                                                  AS tag_ids,
       ta_calcs.avg_probability,
       ta_calcs.avg_consequence_overall,
       ta_calcs.avg_consequence_confidentiality_registered,
       ta_calcs.avg_consequence_confidentiality_organisation,
       ta_calcs.avg_consequence_confidentiality_society,
       ta_calcs.avg_consequence_integrity_registered,
       ta_calcs.avg_consequence_integrity_organisation,
       ta_calcs.avg_consequence_integrity_society,
       ta_calcs.avg_consequence_availability_registered,
       ta_calcs.avg_consequence_availability_organisation,
       ta_calcs.avg_consequence_availability_society,
       ta_calcs.avg_consequence_authenticity_society,
       threat_types.threat_type_list,
       threat_catalogs.catalog_list,
       (CASE
           WHEN ta_calcs.avg_probability IS NOT NULL AND ta_calcs.avg_consequence_overall IS NOT NULL
           THEN ROUND(ta_calcs.avg_probability * ta_calcs.avg_consequence_overall, 2)
           ELSE NULL
       END) as risk_score
FROM registers r
         LEFT JOIN choice_values cv_status ON cv_status.id = r.status
         LEFT JOIN consequence_assessments ca on ca.register_id = r.id
         -- ranked in one pass like the asset view; a correlated OR lookup per register cannot use the relation indexes
         LEFT JOIN (
             SELECT ranked.register_id, ranked.threat_assessment_id
             FROM (
                 SELECT links.register_id,
                        tb.id AS threat_assessment_id,
                        ROW_NUMBER() OVER (PARTITION BY links.register_id ORDER BY tb.created_at DESC, tb.id ASC) AS rn
                 FROM (
                     SELECT rel.relation_a_id AS register_id, rel.relation_b_id AS threat_assessment_id
                     FROM relations rel
                     WHERE rel.relation_b_type = 'THREAT_ASSESSMENT'
                     UNION ALL
                     SELECT rel.relation_b_id, rel.relation_a_id
                     FROM relations rel
                     WHERE rel.relation_a_type = 'THREAT_ASSESSMENT'
                 ) links
                 JOIN threat_assessments tb ON tb.id = links.threat_assessment_id
                 WHERE tb.deleted = false
                   AND tb.hidden = false
             ) ranked
             WHERE ranked.rn = 1
         ) latest_ta ON latest_ta.register_id = r.id
         LEFT JOIN threat_assessments ta ON ta.id = latest_ta.threat_assessment_id
         LEFT JOIN (
             SELECT
                 tar.threat_assessment_id,
                 AVG(tar.probability) as avg_probability,
                 SUM(
                     COALESCE(tar.confidentiality_registered, 0) +
                     COALESCE(tar.confidentiality_organisation, 0) +
                     COALESCE(tar.confidentiality_society, 0) +
                     COALESCE(tar.integrity_registered, 0) +
                     COALESCE(tar.integrity_organisation, 0) +
                     COALESCE(tar.integrity_society, 0) +
                     COALESCE(tar.availability_registered, 0) +
                     COALESCE(tar.availability_organisation, 0) +
                     COALESCE(tar.availability_society, 0) +
                     COALESCE(tar.authenticity_society, 0)
                 ) / NULLIF(SUM(
                     (tar.confidentiality_registered IS NOT NULL) +
                     (tar.confidentiality_organisation IS NOT NULL) +
                     (tar.confidentiality_society IS NOT NULL) +
                     (tar.integrity_registered IS NOT NULL) +
                     (tar.integrity_organisation IS NOT NULL) +
                     (tar.integrity_society IS NOT NULL) +
                     (tar.availability_registered IS NOT NULL) +
                     (tar.availability_organisation IS NOT NULL) +
                     (tar.availability_society IS NOT NULL) +
                     (tar.authenticity_society IS NOT NULL)
                 ), 0) as avg_consequence_overall,
                 COALESCE(AVG(tar.confidentiality_registered), 0) as avg_consequence_confidentiality_registered,
                 COALESCE(AVG(tar.confidentiality_organisation), 0) as avg_consequence_confidentiality_organisation,
                 COALESCE(AVG(tar.confidentiality_society), 0) as avg_consequence_confidentiality_society,
                 COALESCE(AVG(tar.integrity_registered), 0) as avg_consequence_integrity_registered,
                 COALESCE(AVG(tar.integrity_organisation), 0) as avg_consequence_integrity_organisation,
                 COALESCE(AVG(tar.integrity_society), 0) as avg_consequence_integrity_society,
                 COALESCE(AVG(tar.availability_registered), 0) as avg_consequence_availability_registered,
                 COALESCE(AVG(tar.availability_organisation), 0) as avg_consequence_availability_organisation,
                 COALESCE(AVG(tar.availability_society), 0) as avg_consequence_availability_society,
                 COALESCE(AVG(tar.authenticity_society), 0) as avg_consequence_authenticity_society
             FROM threat_assessment_responses tar
             WHERE tar.not_relevant = false
             GROUP BY tar.threat_assessment_id
         ) ta_calcs ON ta_calcs.threat_assessment_id = ta.id
         LEFT JOIN (
             SELECT
                 tar.threat_assessment_id,
                 GROUP_CONCAT(DISTINCT
                     COALESCE(tct.threat_type, ct.threat_type)
                     ORDER BY COALESCE(tct.threat_type, ct.threat_type)
                     SEPARATOR ', '
                 ) as threat_type_list
             FROM threat_assessment_responses tar
             LEFT JOIN threat_catalog_threats tct ON tar.threat_catalog_threat_id = tct.identifier
             LEFT JOIN custom_threats ct ON tar.custom_threat_id = ct.id
             WHERE tar.not_relevant = false
               AND (tct.threat_type IS NOT NULL OR ct.threat_type IS NOT NULL)
             GROUP BY tar.threat_assessment_id
         ) threat_types ON threat_types.threat_assessment_id = ta.id
         LEFT JOIN (
             SELECT
                 tac.threat_assessment_id,
                 GROUP_CONCAT(DISTINCT tc.name ORDER BY tc.name SEPARATOR ', ') as catalog_list
             FROM threat_assessment_catalogs tac
             JOIN threat_catalogs tc ON tac.threat_catalog_identifier = tc.identifier
             WHERE tc.deleted = false
             GROUP BY tac.threat_assessment_id
         ) threat_catalogs ON threat_catalogs.threat_assessment_id = ta.id
         LEFT JOIN registers_responsible_users_mapping rum ON rum.register_id = r.id
         LEFT JOIN users u ON rum.user_uuid = u.uuid
         LEFT JOIN register_custom_responsible_user_mapping crum ON crum.register_id = r.id
         LEFT JOIN users cru ON crum.user_uuid = cru.uuid
         LEFT JOIN registers_responsible_ous_mapping roum ON roum.register_id = r.id
         LEFT JOIN ous ou ON roum.ou_uuid = ou.uuid
         LEFT JOIN registers_departments_mapping rdm ON rdm.register_id = r.id
         LEFT JOIN ous d ON rdm.ou_uuid = d.uuid
         LEFT JOIN properties pr on pr.entity_id = r.id and pr.prop_key = 'asset_assessment'
WHERE r.deleted = false
GROUP BY r.id;


CREATE OR REPLACE VIEW view_gridjs_assets AS
SELECT a.id,
       a.name,
       s.name                                                               as supplier,
       cv.caption                                                           as asset_type,
       GROUP_CONCAT(DISTINCT u.name SEPARATOR ',')                          as responsible_user_names,
       GROUP_CONCAT(DISTINCT u.uuid SEPARATOR ',')                          as responsible_user_uuids,
       GROUP_CONCAT(DISTINCT mu.uuid SEPARATOR ',')                         as manager_uuids,
       GROUP_CONCAT(DISTINCT mu.name SEPARATOR ',')                         as manager_user_names,
       a.updated_at,
       a.asset_status,
       (CASE
            WHEN a.asset_status = 'NOT_STARTED' THEN 1
            WHEN a.asset_status = 'ON_GOING' THEN 2
            WHEN a.asset_status = 'READY' THEN 3
           END
           )                                                                as asset_status_order,
       a.asset_category,
       a.active                                                             AS active,
       (CASE
            WHEN a.asset_category = 'GREEN' THEN 1
            WHEN a.asset_category = 'YELLOW' THEN 2
            WHEN a.asset_category = 'RED' THEN 3
           END
           )                                                                as asset_category_order,
       ta.assessment,
       (CASE
            WHEN ta.assessment = 'GREEN' THEN 1
            WHEN ta.assessment = 'LIGHT_GREEN' THEN 2
            WHEN ta.assessment = 'YELLOW' THEN 3
            WHEN ta.assessment = 'ORANGE' THEN 4
            WHEN ta.assessment = 'RED' THEN 5
           END
           )                                                                as assessment_order,
       concat(COALESCE(a.localized_enums, ''
              ), ' ', COALESCE(ta.localized_enums, ''
                      )
       )                                                                    as localized_enums,
       IF(properties.prop_value IS null, 0, 1)                              AS kitos,
       IF(old_kitos_prop.prop_value IS NULL, 0, 1)                          AS old_kitos,
       MAX(ao.creation_date)                                                AS last_oversight_date,
       (SELECT GROUP_CONCAT(DISTINCT tg.value ORDER BY tg.value SEPARATOR ',')
        FROM asset_tag rt LEFT JOIN tags tg ON rt.tag_id = tg.id
        WHERE rt.asset_id = a.id)                                           AS tag_names,
       (SELECT GROUP_CONCAT(DISTINCT tg.id ORDER BY tg.value SEPARATOR ',')
        FROM asset_tag rt LEFT JOIN tags tg ON rt.tag_id = tg.id
        WHERE rt.asset_id = a.id)                                           AS tag_ids,
       CASE
           WHEN EXISTS (SELECT 1
                        FROM assets_suppliers
                        WHERE asset_id = a.id
                          AND third_country_transfer = 'YES') THEN TRUE
           ELSE FALSE
       END                                                                  AS has_third_country_transfer,
       -- one lookup per side so each uses its index; <> a.id keeps a self-relation counted once
       (SELECT COUNT(rel.id)
        FROM relations rel
        WHERE rel.relation_a_id = a.id
          AND (rel.relation_a_type = 'REGISTER' OR rel.relation_b_type = 'REGISTER'))
       + (SELECT COUNT(rel.id)
          FROM relations rel
          WHERE rel.relation_b_id = a.id
            AND rel.relation_a_id <> a.id
            AND (rel.relation_a_type = 'REGISTER' OR rel.relation_b_type = 'REGISTER')) as registers,
       ta_calcs.avg_probability,
       ta_calcs.avg_consequence_overall,
       ta_calcs.avg_consequence_confidentiality_registered,
       ta_calcs.avg_consequence_confidentiality_organisation,
       ta_calcs.avg_consequence_confidentiality_society,
       ta_calcs.avg_consequence_integrity_registered,
       ta_calcs.avg_consequence_integrity_organisation,
       ta_calcs.avg_consequence_integrity_society,
       ta_calcs.avg_consequence_availability_registered,
       ta_calcs.avg_consequence_availability_organisation,
       ta_calcs.avg_consequence_availability_society,
       ta_calcs.avg_consequence_authenticity_society,
       threat_types.threat_type_list,
       threat_catalogs.catalog_list,
       (CASE
           WHEN ta_calcs.avg_probability IS NOT NULL AND ta_calcs.avg_consequence_overall IS NOT NULL
           THEN ROUND(ta_calcs.avg_probability * ta_calcs.avg_consequence_overall, 2)
           ELSE NULL
       END) as risk_score,
       departments.department_names,
       a.description,
       operation_responsible.operation_responsible_user_names,
       operation_responsible.operation_responsible_user_uuids,
       a.criticality,
       (CASE
            WHEN a.criticality = 'CRITICAL' THEN 1
            WHEN a.criticality = 'NON_CRITICAL' THEN 2
           END
           )                                                                as criticality_order,
       a.socially_critical,
       a.ai_status,
       ai_assessment.ai_risk_factor,
       (CASE
            WHEN ai_assessment.ai_risk_factor = 'MINIMAL' THEN 1
            WHEN ai_assessment.ai_risk_factor = 'LIMITED' THEN 2
            WHEN ai_assessment.ai_risk_factor = 'HIGH' THEN 3
            WHEN ai_assessment.ai_risk_factor = 'PROHIBITED' THEN 4
           END
           )                                                                as ai_risk_factor_order,
       a.contract_date,
       a.contract_termination,
       a.termination_notice,
       a.data_processing_agreement_status,
       a.data_processing_agreement_date,
       a.archive,
       a.asset_measure_status,
       (CASE
            WHEN a.asset_measure_status = 'GREEN' THEN 1
            WHEN a.asset_measure_status = 'YELLOW' THEN 2
            WHEN a.asset_measure_status = 'RED' THEN 3
           END
           )                                                                as asset_measure_status_order,
       a.threat_assessment_opt_out,
       (CASE
            WHEN a.threat_assessment_opt_out = true THEN 0
            WHEN ta.assessment = 'GREEN' THEN 1
            WHEN ta.assessment = 'LIGHT_GREEN' THEN 2
            WHEN ta.assessment = 'YELLOW' THEN 3
            WHEN ta.assessment = 'ORANGE' THEN 4
            WHEN ta.assessment = 'RED' THEN 5
           END
           )                                                                as risk_assessment_opt_out_status_order,
       a.dpia_opt_out,
       dpia_latest.dpia_screening_conclusion,
       (CASE
            WHEN a.dpia_opt_out = true THEN 0
            WHEN dpia_latest.dpia_screening_conclusion = 'GREEN' THEN 1
            WHEN dpia_latest.dpia_screening_conclusion = 'YELLOW' THEN 2
            WHEN dpia_latest.dpia_screening_conclusion = 'RED' THEN 3
            WHEN dpia_latest.dpia_screening_conclusion = 'GREY' THEN 4
           END
           )                                                                as dpia_status_order,
       a.tia_opt_out,
       tia_latest.assessment                                                as tia_assessment,
       (CASE
            WHEN a.tia_opt_out = true THEN 0
            WHEN tia_latest.assessment = 'GREEN' THEN 1
            WHEN tia_latest.assessment = 'YELLOW' THEN 2
            WHEN tia_latest.assessment = 'RED' THEN 3
           END
           )                                                                as tia_status_order
FROM assets a
         LEFT JOIN suppliers s on s.id = a.supplier_id
         LEFT JOIN ai_assessment ON ai_assessment.asset_id = a.id AND a.ai_status = 'YES'
         LEFT JOIN properties ON properties.entity_id = a.id and properties.prop_key = 'kitos_uuid'
         LEFT JOIN properties old_kitos_prop ON old_kitos_prop.entity_id = a.id AND old_kitos_prop.prop_key = 'old_kitos_usage_uuid'
         -- ranked in one pass; a correlated newest-row lookup per asset cannot use the relation indexes
         LEFT JOIN (
             SELECT ranked.asset_id, ranked.threat_assessment_id
             FROM (
                 SELECT links.asset_id,
                        tb.id AS threat_assessment_id,
                        ROW_NUMBER() OVER (PARTITION BY links.asset_id ORDER BY tb.created_at DESC, tb.id ASC) AS rn
                 FROM (
                     SELECT r.relation_a_id AS asset_id, r.relation_b_id AS threat_assessment_id
                     FROM relations r
                     WHERE r.relation_b_type = 'THREAT_ASSESSMENT'
                     UNION ALL
                     SELECT r.relation_b_id, r.relation_a_id
                     FROM relations r
                     WHERE r.relation_a_type = 'THREAT_ASSESSMENT'
                 ) links
                 JOIN threat_assessments tb ON tb.id = links.threat_assessment_id
                 WHERE tb.deleted = false
                   AND tb.hidden = false
             ) ranked
             WHERE ranked.rn = 1
         ) latest_ta ON latest_ta.asset_id = a.id
         LEFT JOIN threat_assessments ta ON ta.id = latest_ta.threat_assessment_id
         LEFT JOIN (
             SELECT
                 tar.threat_assessment_id,
                 AVG(tar.probability) as avg_probability,
                 SUM(
                     COALESCE(tar.confidentiality_registered, 0) +
                     COALESCE(tar.confidentiality_organisation, 0) +
                     COALESCE(tar.confidentiality_society, 0) +
                     COALESCE(tar.integrity_registered, 0) +
                     COALESCE(tar.integrity_organisation, 0) +
                     COALESCE(tar.integrity_society, 0) +
                     COALESCE(tar.availability_registered, 0) +
                     COALESCE(tar.availability_organisation, 0) +
                     COALESCE(tar.availability_society, 0) +
                     COALESCE(tar.authenticity_society, 0)
                 ) / NULLIF(SUM(
                     (tar.confidentiality_registered IS NOT NULL) +
                     (tar.confidentiality_organisation IS NOT NULL) +
                     (tar.confidentiality_society IS NOT NULL) +
                     (tar.integrity_registered IS NOT NULL) +
                     (tar.integrity_organisation IS NOT NULL) +
                     (tar.integrity_society IS NOT NULL) +
                     (tar.availability_registered IS NOT NULL) +
                     (tar.availability_organisation IS NOT NULL) +
                     (tar.availability_society IS NOT NULL) +
                     (tar.authenticity_society IS NOT NULL)
                 ), 0) as avg_consequence_overall,
                 COALESCE(AVG(tar.confidentiality_registered), 0) as avg_consequence_confidentiality_registered,
                 COALESCE(AVG(tar.confidentiality_organisation), 0) as avg_consequence_confidentiality_organisation,
                 COALESCE(AVG(tar.confidentiality_society), 0) as avg_consequence_confidentiality_society,
                 COALESCE(AVG(tar.integrity_registered), 0) as avg_consequence_integrity_registered,
                 COALESCE(AVG(tar.integrity_organisation), 0) as avg_consequence_integrity_organisation,
                 COALESCE(AVG(tar.integrity_society), 0) as avg_consequence_integrity_society,
                 COALESCE(AVG(tar.availability_registered), 0) as avg_consequence_availability_registered,
                 COALESCE(AVG(tar.availability_organisation), 0) as avg_consequence_availability_organisation,
                 COALESCE(AVG(tar.availability_society), 0) as avg_consequence_availability_society,
                 COALESCE(AVG(tar.authenticity_society), 0) as avg_consequence_authenticity_society
             FROM threat_assessment_responses tar
             WHERE tar.not_relevant = false
             GROUP BY tar.threat_assessment_id
         ) ta_calcs ON ta_calcs.threat_assessment_id = ta.id
         LEFT JOIN (
             SELECT
                 tar.threat_assessment_id,
                 GROUP_CONCAT(DISTINCT
                     COALESCE(tct.threat_type, ct.threat_type)
                     ORDER BY COALESCE(tct.threat_type, ct.threat_type)
                     SEPARATOR ', '
                 ) as threat_type_list
             FROM threat_assessment_responses tar
             LEFT JOIN threat_catalog_threats tct ON tar.threat_catalog_threat_id = tct.identifier
             LEFT JOIN custom_threats ct ON tar.custom_threat_id = ct.id
             WHERE tar.not_relevant = false
               AND (tct.threat_type IS NOT NULL OR ct.threat_type IS NOT NULL)
             GROUP BY tar.threat_assessment_id
         ) threat_types ON threat_types.threat_assessment_id = ta.id
         LEFT JOIN (
             SELECT
                 tac.threat_assessment_id,
                 GROUP_CONCAT(DISTINCT tc.name ORDER BY tc.name SEPARATOR ', ') as catalog_list
             FROM threat_assessment_catalogs tac
             JOIN threat_catalogs tc ON tac.threat_catalog_identifier = tc.identifier
             WHERE tc.deleted = false
             GROUP BY tac.threat_assessment_id
         ) threat_catalogs ON threat_catalogs.threat_assessment_id = ta.id
         LEFT JOIN assets_responsible_users_mapping ru ON ru.asset_id = a.id
         LEFT JOIN users u ON ru.user_uuid = u.uuid
         LEFT JOIN choice_values cv ON a.asset_type = cv.id
         LEFT JOIN assets_users_mapping aum ON aum.asset_id = a.id
         LEFT JOIN users mu ON aum.user_uuid = mu.uuid
         LEFT JOIN assets_oversight ao ON ao.asset_id = a.id
         LEFT JOIN (
             SELECT adm.asset_id,
                    GROUP_CONCAT(DISTINCT ou.name ORDER BY ou.name SEPARATOR ',') AS department_names
             FROM assets_departments_mapping adm
                      JOIN ous ou ON ou.uuid = adm.ou_uuid
             GROUP BY adm.asset_id
         ) departments ON departments.asset_id = a.id
         LEFT JOIN (
             SELECT orum.asset_id,
                    GROUP_CONCAT(DISTINCT oru.name ORDER BY oru.name SEPARATOR ',') AS operation_responsible_user_names,
                    GROUP_CONCAT(DISTINCT oru.uuid SEPARATOR ',')                   AS operation_responsible_user_uuids
             FROM assets_operation_responsible_users_mapping orum
                      JOIN users oru ON oru.uuid = orum.user_uuid
             GROUP BY orum.asset_id
         ) operation_responsible ON operation_responsible.asset_id = a.id
         LEFT JOIN (
             SELECT daa.asset_id,
                    (SELECT ds2.conclusion FROM dpia_screening ds2 WHERE ds2.dpia_id = d.id LIMIT 1) AS dpia_screening_conclusion
             FROM dpia_asset daa
                      JOIN dpia d ON d.id = daa.dpia_id
             WHERE d.deleted = false
               AND d.id = (
                   SELECT db.id
                   FROM dpia db
                            JOIN dpia_asset daa2 ON daa2.dpia_id = db.id
                   WHERE daa2.asset_id = daa.asset_id
                     AND db.deleted = false
                   ORDER BY db.created_at DESC
                   LIMIT 1
               )
         ) dpia_latest ON dpia_latest.asset_id = a.id
         LEFT JOIN (
             SELECT asset_id, assessment
             FROM tia t1
             WHERE t1.id = (
                 SELECT t2.id FROM tia t2
                 WHERE t2.asset_id = t1.asset_id
                 ORDER BY t2.id DESC LIMIT 1
             )
         ) tia_latest ON tia_latest.asset_id = a.id
WHERE a.deleted = false
GROUP BY a.id;


CREATE OR REPLACE VIEW view_gridjs_assessments AS
SELECT t.id,
       TRIM(t.name)                                                                                                                                                  AS name,
       t.responsible_uuid,
       t.responsible_ou_uuid,
       t.threat_assessment_type                                                                                                                                      AS type,
       t.threat_assessment_report_user_uuid                                                                                                                          AS signer_uuid,
       t.threat_assessment_report_approval_status,
       t.updated_at                                                                                                                                                  AS date,
       t.assessment,
       t.hidden,
       t.localized_enums,
       (CASE
            WHEN t.assessment = 'GREEN' THEN 1
            WHEN t.assessment = 'LIGHT_GREEN' THEN 2
            WHEN t.assessment = 'YELLOW' THEN 3
            WHEN t.assessment = 'ORANGE' THEN 4
            WHEN t.assessment = 'RED' THEN 5
           END)                                                                                                                                                      AS assessment_order,
       -- one lookup per side so each uses its index; <> t.id keeps a self-relation counted once
       (SELECT COUNT(r.id) FROM relations r WHERE r.relation_a_id = t.id AND (r.relation_a_type = 'TASK' OR r.relation_b_type = 'TASK'))
       + (SELECT COUNT(r.id) FROM relations r WHERE r.relation_b_id = t.id AND r.relation_a_id <> t.id AND (r.relation_a_type = 'TASK' OR r.relation_b_type = 'TASK')) AS tasks,
       (SELECT COUNT(r.id)
        FROM relations r
                 JOIN tasks task ON task.id = r.relation_a_id
        WHERE r.relation_b_id = t.id
          AND r.relation_a_type = 'TASK'
          AND EXISTS (SELECT 1 FROM task_logs tl WHERE tl.task_id = task.id))
       + (SELECT COUNT(r.id)
          FROM relations r
                   JOIN tasks task ON task.id = r.relation_b_id
          WHERE r.relation_a_id = t.id
            AND r.relation_b_type = 'TASK'
            AND EXISTS (SELECT 1 FROM task_logs tl WHERE tl.task_id = task.id))                                                                                      AS completed_tasks,
       t.from_external_source,
       t.external_link,
       GROUP_CONCAT(DISTINCT
                    CASE
                        WHEN rel.relation_a_type = 'ASSET' AND rel.relation_b_type = 'THREAT_ASSESSMENT' THEN CONCAT('ASSET:', rel.relation_a_id, ':', rel.relation_a_name)
                        WHEN rel.relation_b_type = 'ASSET' AND rel.relation_a_type = 'THREAT_ASSESSMENT' THEN CONCAT('ASSET:', rel.relation_b_id, ':', rel.relation_b_name)
                        WHEN rel.relation_a_type = 'REGISTER' AND rel.relation_b_type = 'THREAT_ASSESSMENT' THEN CONCAT('REGISTER:', rel.relation_a_id, ':', rel.relation_a_name)
                        WHEN rel.relation_b_type = 'REGISTER' AND rel.relation_a_type = 'THREAT_ASSESSMENT' THEN CONCAT('REGISTER:', rel.relation_b_id, ':', rel.relation_b_name)
                        END
                    ORDER BY
                    CASE
                        WHEN rel.relation_a_type IN ('ASSET', 'REGISTER') AND rel.relation_b_type = 'THREAT_ASSESSMENT' THEN rel.relation_a_name
                        WHEN rel.relation_b_type IN ('ASSET', 'REGISTER') AND rel.relation_a_type = 'THREAT_ASSESSMENT' THEN rel.relation_b_name
                        END ASC
                    SEPARATOR '||'
       )                                                                                                                                                             AS related_assets_and_registers,
       (SELECT GROUP_CONCAT(DISTINCT tc.name ORDER BY tc.name ASC SEPARATOR ',')
        FROM threat_assessment_catalogs tac
                 LEFT JOIN threat_catalogs tc ON tac.threat_catalog_identifier = tc.identifier
        WHERE tac.threat_assessment_id = t.id
          AND tc.deleted = false)                                                                                                                                    AS threat_catalogs,
       (SELECT GROUP_CONCAT(DISTINCT tg.value ORDER BY tg.value SEPARATOR ',')
        FROM threat_assessment_tag rt LEFT JOIN tags tg ON rt.tag_id = tg.id
        WHERE rt.threat_assessment_id = t.id)                                                                                                                       AS tag_names,
       (SELECT GROUP_CONCAT(DISTINCT tg.id ORDER BY tg.value SEPARATOR ',')
        FROM threat_assessment_tag rt LEFT JOIN tags tg ON rt.tag_id = tg.id
        WHERE rt.threat_assessment_id = t.id)                                                                                                                       AS tag_ids,
       asset_users.responsible_user_uuids,
       asset_users.manager_uuids
FROM threat_assessments t
         -- collected in one pass; a correlated OR lookup per assessment cannot use the relation indexes
         LEFT JOIN (
             SELECT links.threat_assessment_id,
                    GROUP_CONCAT(DISTINCT arum.user_uuid SEPARATOR ',') AS responsible_user_uuids,
                    GROUP_CONCAT(DISTINCT aum.user_uuid SEPARATOR ',')  AS manager_uuids
             FROM (
                 SELECT rel.relation_a_id AS threat_assessment_id, rel.relation_b_id AS asset_id
                 FROM relations rel
                 WHERE rel.relation_a_type = 'THREAT_ASSESSMENT' AND rel.relation_b_type = 'ASSET'
                 UNION ALL
                 SELECT rel.relation_b_id, rel.relation_a_id
                 FROM relations rel
                 WHERE rel.relation_b_type = 'THREAT_ASSESSMENT' AND rel.relation_a_type = 'ASSET'
             ) links
             JOIN assets a2 ON a2.id = links.asset_id AND a2.deleted = false
             LEFT JOIN assets_responsible_users_mapping arum ON arum.asset_id = a2.id
             LEFT JOIN assets_users_mapping aum ON aum.asset_id = a2.id
             GROUP BY links.threat_assessment_id
         ) asset_users ON asset_users.threat_assessment_id = t.id
         LEFT JOIN relations rel ON (
    (rel.relation_a_type = 'THREAT_ASSESSMENT' AND rel.relation_a_id = t.id AND rel.relation_b_type IN ('ASSET', 'REGISTER'))
        OR (rel.relation_b_type = 'THREAT_ASSESSMENT' AND rel.relation_b_id = t.id AND rel.relation_a_type IN ('ASSET', 'REGISTER'))
    )
WHERE t.deleted = false
GROUP BY t.id;

CREATE OR REPLACE VIEW view_gridjs_documents AS
SELECT d.id,
       d.name,
       cv_type.caption                                                              as document_type,
       cv_type.id                                                                   as document_type_order,
       d.responsible_uuid,
       d.next_revision,
       d.status,
       (CASE
            WHEN d.status = 'NOT_STARTED' THEN 1
            WHEN d.status = 'IN_PROGRESS' THEN 2
            WHEN d.status = 'READY' THEN 3
           END)                                                             as status_order,
       d.localized_enums,
       responsible_ou.name                                                  AS responsible_ou_name,
       department_ou.name                                                   AS department_name,
       GROUP_CONCAT(COALESCE(tg.value, '') ORDER BY tg.value SEPARATOR ',') AS tag_names,
       GROUP_CONCAT(COALESCE(tg.id, '') ORDER BY tg.value SEPARATOR ',')    AS tag_ids
FROM documents d
         LEFT JOIN choice_values cv_type ON cv_type.id = d.document_type
         LEFT JOIN ous responsible_ou ON responsible_ou.uuid = d.responsible_ou_uuid
         LEFT JOIN ous department_ou ON department_ou.uuid = d.department_uuid
         LEFT JOIN document_tag rt on rt.document_id = d.id
         LEFT JOIN tags tg on rt.tag_id = tg.id
WHERE d.deleted = false
GROUP BY d.id;

CREATE OR REPLACE VIEW view_responsible_users AS
SELECT uuid,
       name,
       user_id,
       email,
       active,
       GROUP_CONCAT(DISTINCT id ORDER BY id SEPARATOR ',') AS responsible_relatable_ids
FROM (SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             t.id
      FROM users u
           LEFT JOIN task_responsible_users tru ON u.uuid = tru.user_uuid
           LEFT JOIN tasks t ON tru.task_id = t.id AND t.deleted = 0

      UNION ALL

      SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             d.id
      FROM users u
               LEFT JOIN documents d ON u.uuid = d.responsible_uuid and deleted = 0

      UNION ALL

      SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             s.id
      FROM users u
               LEFT JOIN standard_sections s ON u.uuid = s.responsible_user_uuid and deleted = 0

      UNION ALL

      SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             su.id
      FROM users u
               LEFT JOIN suppliers su ON u.uuid = su.responsible_uuid and deleted = 0

      UNION ALL

      SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             ta.id
      FROM users u
               LEFT JOIN threat_assessments ta ON u.uuid = ta.responsible_uuid and deleted = 0

      UNION ALL

      SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             r.id
      FROM users u
               LEFT JOIN registers_responsible_users_mapping rr ON u.uuid = rr.user_uuid
               LEFT JOIN registers r ON rr.register_id = r.id and deleted = 0

      UNION ALL

      SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             a.id
      FROM users u
               LEFT JOIN assets_responsible_users_mapping ar ON u.uuid = ar.user_uuid
               LEFT JOIN assets a ON ar.asset_id = a.id and deleted = 0

      UNION ALL

      SELECT u.uuid,
             u.name,
             u.user_id,
             u.email,
             u.active,
             a.id
      FROM users u
               LEFT JOIN assets a ON a.oversight_responsible_uuid = u.uuid AND a.deleted = 0) AS combined_ids
GROUP BY uuid, name, user_id, email, active
HAVING responsible_relatable_ids IS NOT NULL;

CREATE OR REPLACE VIEW view_gridjs_dbs_assets AS
SELECT a.id,
       a.name,
       a.last_sync,
       s.name                                               as supplier,
       GROUP_CONCAT(a2.id ORDER BY a2.id SEPARATOR ',')     AS assets_ids,
       GROUP_CONCAT(a2.name ORDER BY a2.name SEPARATOR ',') AS asset_names,
       GROUP_CONCAT(DISTINCT a2.data_processing_agreement_status ORDER BY a2.data_processing_agreement_status SEPARATOR ',') AS dpa_statuses
FROM dbs_asset a
         LEFT JOIN dbs_supplier s on a.dbs_supplier_id = s.id
         LEFT JOIN relations r on ((r.relation_a_id = a.id OR r.relation_b_id = a.id) AND (r.relation_a_type = 'DBSASSET' OR r.relation_b_type = 'DBSASSET'))
         LEFT JOIN assets a2 on (r.relation_a_id = a2.id OR r.relation_b_id = a2.id) AND a2.deleted = false
WHERE a.deleted = false
GROUP BY a.id;

CREATE OR REPLACE VIEW view_gridjs_dbs_oversights AS
SELECT a.id,
       a.name,
       s.name                                                                                as supplier,
       s.id                                                                                  as supplier_id,
       (CASE
            WHEN a.data_processing_agreement_status = 'NO' THEN 'Ingen databehandleraftale'
            WHEN a.data_processing_agreement_status = 'NOT_RELEVANT' THEN 'Ikke relevant'
            ELSE cv_supervisory.caption
           END)                                                                              as supervisory_model,
       -- Filteret på "Tilsynsform" skal også ramme de yderligere tilsynsmodeller
       CONCAT_WS(', ',
                 (CASE
                      WHEN a.data_processing_agreement_status = 'NO' THEN 'Ingen databehandleraftale'
                      WHEN a.data_processing_agreement_status = 'NOT_RELEVANT' THEN 'Ikke relevant'
                      ELSE cv_supervisory.caption
                     END),
                 (SELECT GROUP_CONCAT(cv_add.caption ORDER BY cv_add.caption SEPARATOR ', ')
                  FROM assets_additional_supervisory_models aasm
                           JOIN choice_values cv_add ON cv_add.id = aasm.choice_value_id
                  WHERE aasm.asset_id = a.id))                                               as supervisory_models,
       cv_last_inspection.caption                                                            as last_inspection_supervision_model,
       a.data_processing_agreement_status,
       (CASE
            WHEN a.data_processing_agreement_status = 'YES' THEN 1
            WHEN a.data_processing_agreement_status = 'ON_GOING' THEN 2
            WHEN a.data_processing_agreement_status = 'NO' THEN 3
            WHEN a.data_processing_agreement_status = 'NOT_RELEVANT' THEN 4
            ELSE 99
           END)                                                                              as data_processing_agreement_status_order,
       a.data_processing_agreement_date,
       COALESCE(a.data_processing_agreement_date, DATE('9999-12-31'))                        as data_processing_agreement_date_order,
       a.data_processing_agreement_link,
       CONCAT(IF(COALESCE(TRIM(a.data_processing_agreement_link), '') = '', '1', '0'),
              COALESCE(a.data_processing_agreement_link, ''))                                as data_processing_agreement_link_order,
       GROUP_CONCAT(da.id ORDER BY da.id SEPARATOR ',')                                      AS dbs_assets,
       GROUP_CONCAT(da.name ORDER BY da.name SEPARATOR ',')                                  AS dbs_asset_names,
       a.oversight_responsible_uuid,
       latest_ao.creation_date                                                               as last_inspection,
       latest_ao.status                                                                      as last_inspection_status,
       IF(tl.id is null, t.id, null)                                                         AS outstanding_task_id,
       concat(COALESCE(a.localized_enums, ''), ' ', COALESCE(latest_ao.localized_enums, '')) as localized_enums
FROM assets a
         LEFT JOIN suppliers s on s.id = a.supplier_id
         -- creation_date er en dato: flere tilsyn samme dag afgøres på id, så det seneste vinder
         LEFT JOIN assets_oversight latest_ao ON latest_ao.id = (SELECT ao.id
                                                                FROM assets_oversight ao
                                                                WHERE ao.asset_id = a.id
                                                                ORDER BY ao.creation_date DESC, ao.id DESC
                                                                LIMIT 1)
         LEFT JOIN choice_values cv_supervisory ON cv_supervisory.id = a.supervisory_model
         LEFT JOIN choice_values cv_last_inspection ON cv_last_inspection.id = latest_ao.supervision_model
         LEFT JOIN relations r on ((r.relation_a_id = a.id OR r.relation_b_id = a.id) AND (r.relation_a_type = 'DBSASSET' OR r.relation_b_type = 'DBSASSET'))
         LEFT JOIN dbs_asset da on r.relation_a_id = da.id OR r.relation_b_id = da.id
         LEFT JOIN relations r1 on ((r1.relation_a_id = da.id OR r1.relation_b_id = da.id) AND (r1.relation_a_type = 'TASK' OR r1.relation_b_type = 'TASK'))
         LEFT JOIN tasks t on r1.relation_a_id = t.id or r1.relation_b_id = t.id
         LEFT JOIN task_logs tl on tl.task_id = t.id
WHERE a.deleted = false
GROUP BY a.id;

CREATE OR REPLACE VIEW view_gridjs_dpia AS
SELECT d.id,
       d.name,
       (SELECT us.name FROM users us WHERE us.uuid = d.responsible_user_uuid)                                                                                        AS responsible_user_name,
       (SELECT us.uuid FROM users us WHERE us.uuid = d.responsible_user_uuid)                                                                                        AS responsible_user_uuid,
       (SELECT ou.name FROM ous ou WHERE ou.uuid = d.responsible_ou_uuid)                                                                                            AS responsible_ou_name,
       d.user_updated_date,
       (SELECT COUNT(r.id) FROM relations r WHERE (r.relation_a_id = d.id OR r.relation_b_id = d.id) AND (r.relation_a_type = 'TASK' OR r.relation_b_type = 'TASK')) AS task_count,
       COALESCE((SELECT dr2.dpia_report_approval_status FROM dpia_report dr2 WHERE dr2.dpia_id = d.id ORDER BY dr2.id DESC LIMIT 1),
                'NOT_SENT')                                                                                                                                            AS report_approval_status,
       (SELECT sc.conclusion FROM dpia_screening sc WHERE sc.dpia_id = d.id)                                                                                         as screening_conclusion,
       d.from_external_source                                                                                                                                        as is_external,
       dr.report_approver_uuid                                                                                                                                       AS approver_uuid,
       dr.report_approver_uuid                                                                                                                                       AS signer_uuid,
       GROUP_CONCAT(COALESCE(tg.value, '') ORDER BY tg.value SEPARATOR ',')                                                                                          AS tag_names,
       GROUP_CONCAT(COALESCE(tg.id, '') ORDER BY tg.value SEPARATOR ',')                                                                                             AS tag_ids,
       CONCAT_WS(',', d.responsible_user_uuid,
                 (SELECT GROUP_CONCAT(DISTINCT arum.user_uuid SEPARATOR ',')
                  FROM dpia_asset da
                           JOIN assets a2 ON a2.id = da.asset_id AND a2.deleted = false
                           JOIN assets_responsible_users_mapping arum ON arum.asset_id = a2.id
                  WHERE da.dpia_id = d.id))                                                                                                                          AS responsible_user_uuids,
       (SELECT GROUP_CONCAT(DISTINCT aum.user_uuid SEPARATOR ',')
        FROM dpia_asset da
                 JOIN assets a2 ON a2.id = da.asset_id AND a2.deleted = false
                 JOIN assets_users_mapping aum ON aum.asset_id = a2.id
        WHERE da.dpia_id = d.id)                                                                                                                                     AS manager_uuids
FROM dpia d
         LEFT JOIN dpia_report dr ON d.id = dr.dpia_id
         LEFT JOIN dpia_tag rt on rt.dpia_id = d.id
         LEFT JOIN tags tg on rt.tag_id = tg.id
WHERE d.deleted = false
GROUP BY d.id, d.name, d.responsible_user_uuid, d.responsible_ou_uuid,
         d.user_updated_date, d.from_external_source, dr.report_approver_uuid;

CREATE OR REPLACE VIEW view_gridjs_catalogs AS
SELECT tc.identifier                                                                                       AS identifier,
       tc.name                                                                                             AS name,
       tc.hidden                                                                                           AS hidden,
       (SELECT COUNT(1) FROM threat_catalog_threats tct WHERE tct.thread_catalog_identifier = tc.identifier) AS threat_count,
       EXISTS(SELECT 1 FROM threat_assessment_catalogs tac WHERE tac.threat_catalog_identifier = tc.identifier) AS in_use
FROM threat_catalogs tc
WHERE tc.deleted = false;