package dk.digitalidentity.model.api;

public interface Examples {

    String OFFSET_DATE_TIME_EXAMPLE = "2023-09-27T11:20:17+02:00";

    String USER_EXAMPLE = "Bruger Brugersen";

    String VERSION_EXAMPLE = "1";
    String ID_EXAMPLE = "1";

    String SUPPLIER_NAME_EXAMPLE = "Digital Identity ApS";

    String ASSET_NAME_EXAMPLE = "OS2compliance";
    String ASSET_DESCRIPTION_EXAMPLE = "A long description of the asset";
    String ASSET_DPA_EXAMPLE = "ON_GOING";
    String ASSET_DPA_DATE_EXAMPLE = "29/09-2023";
    String ASSET_CONTRACT_TERMINATION_NOTICE_EXAMPLE = "3 uger";
    String ASSET_STATUS_EXAMPLE = "READY";
    String ASSET_CRITICALITY_EXAMPLE = "CRITICAL";
    String ASSET_SOC_CRITICALITY_EXAMPLE = "true";
    String ASSET_PRODUCT_LINKS_EXAMPLE = "[\"https://www.os2.eu/os2compliance\"]";
    String ASSET_EMERGENCY_LINK_EXAMPLE = "https://confluence/emergency";
    String ASSET_RE_ESTAB_LINK_EXAMPLE = "https://confluence/reestab";
    String ASSET_CONTRACT_LINK_EXAMPLE = "https://confluence/itsystem/contract";
    String ASSET_DPA_LINK_EXAMPLE = "http://example-url.com/some-document.doc";
    String ASSET_DPA_SUPERVISION_EXAMPLE = "ISAE_3000";
    String ASSET_DPA_SUPERVISION_FREQ_EXAMPLE = "YEARLY";
    String ASSET_DPA_INSPECTION_SETTING_EXAMPLE = "DATE";

    String USER_UUID_EXAMPLE = "f2dad6d3-79a3-426b-986f-ac568d759983";
    String USER_ID_EXAMPLE = "kbp";

    String USER_NAME_EXAMPLE = "Kaspar Bach Pedersen";
    String USER_EMAIL_EXAMPLE = "eksempel@email.com";

    String OU_UUID_EXAMPLE = "d223b3d3-dabe-4d68-9fa8-2b0f27cf1626";
    String OU_PARENT_UUID_EXAMPLE = "8b8ee295-e659-4e94-8a4d-853d2f2b0e1d";
    String OU_NAME_EXAMPLE = "Borgerservice";
    String POSITION_NAME_EXAMPLE = "Sagsbehandler";

    String SUPPLIER_STATUS_EXAMPLE = "IN_PROGRESS";
    String DOCUMENT_STATUS_EXAMPLE = "IN_PROGRESS";
    String DOCUMENT_TYPE_EXAMPLE = "GUIDE";
    String DOCUMENT_TYPE_NEW_EXAMPLE = "document-type-procedure-123456";
    String DOCUMENT_DESCRIPTION_EXAMPLE = "En beskrivelse af dokumentet";
    String DOCUMENT_LINK_EXAMPLE = "http://someurl.com/filename.doc";
    String DOCUMENT_VERSION_EXAMPLE = "1.2b";
    String DOCUMENT_REVISION_INTERVAL_EXAMPLE = "EVERY_SECOND_YEAR";

    String CVR_EXAMPLE = "36074051";
    String ZIP_EXAMPLE = "8260";
    String CITY_EXAMPLE = "Viby J";
    String ADDRESS_EXAMPLE = "Gunnar Clausens Vej 68";

    String CONTACT_EXAMPLE = "Brian Storm Graversen";

    String PHONE_EXAMPLE = "12345678";
    String EMAIL_EXAMPLE = "kontakt@digital-identity.dk";
    String COUNTRY_EXAMPLE = "Danmark";

    String HTML_DESC_EXAMPLE = "<h2>En eksempel overskrift</h2><p><strong>En eksempel beskrivelse</strong></p>";

    String PROPERTY_KEY_EXAMPLE = "mysystem_id";
    String PROPERTY_VALUE = "1234ABC";

    String PAGE_TOTAL_PAGES_EXAMPLE = "3";
    String PAGE_CURRENT_ITEMS_EXAMPLE = "100";
    String PAGE_TOTAL_COUNT_EXAMPLE = "250";
    String PAGE_TOTAL_PAGE_NUMBER_EXAMPLE = "0";

    String ASSET_TYPE_IDENTIFIER = "asset-type-it-system-83AF9E";
    String SUPERVISORY_MODEL_IDENTIFIER = "supervision-model-dbs-123456";
    String ASSET_TYPE_NAME = "IT-system";
	String ASSET_ARCHIVE_EXAMPLE = "UNDECIDED";
	String ASSET_OVERSIGHT_CONCLUSION_EXAMPLE = "Leverandøren lever op til databehandleraftalen";
	String ASSET_OVERSIGHT_STATUS_EXAMPLE = "GREEN";
	String ASSET_OVERSIGHT_DBS_LINK_EXAMPLE = "https://dbs/rapport/123";
	String ASSET_OVERSIGHT_DOCUMENTATION_LINK_EXAMPLE = "https://confluence/tilsyn";

	String TASK_NAME_EXAMPLE = "Gennemgå adgangsrettigheder";
	String TASK_DESCRIPTION_EXAMPLE = "En beskrivelse af opgaven";
	String TASK_TYPE_EXAMPLE = "CHECK";
	String TASK_DATE_EXAMPLE = "2026-12-31";
	String TASK_REPETITION_EXAMPLE = "YEARLY";
	String TASK_STATUS_EXAMPLE = "FUTURE";
	String TASK_NOTE_EXAMPLE = "Afventer svar fra leverandør";
	String TASK_NOTIFICATION_EXAMPLE = "SEVENDAYSBEFORE";
	String TASK_LINK_EXAMPLE = "https://confluence/procedure";
	String TASK_LINK_NAME_EXAMPLE = "Procedure for adgangsstyring";
	String TASK_TEMPLATE_IDENTIFIER_EXAMPLE = "task-description-template-123456";
	String TASK_TEMPLATE_NAME_EXAMPLE = "Standardbeskrivelse";
	String TAG_ID_EXAMPLE = "3";
	String TAG_VALUE_EXAMPLE = "GDPR";

	String REGISTER_NAME_EXAMPLE = "Sagsbehandling af byggesager";
	String REGISTER_DESCRIPTION_EXAMPLE = "En beskrivelse af behandlingsaktiviteten";
	String REGISTER_PURPOSE_EXAMPLE = "Behandling af byggesager efter byggeloven";
	String REGISTER_CRITICALITY_EXAMPLE = "CRITICAL";
	String REGISTER_INFORMATION_OBLIGATION_EXAMPLE = "YES";
	String CHOICE_VALUE_IDENTIFIER_EXAMPLE = "register-status-not-started-123456";
	String CHOICE_VALUE_NAME_EXAMPLE = "Ikke påbegyndt";
	String KLE_MAIN_GROUP_EXAMPLE = "02";
	String KLE_GROUP_EXAMPLE = "02.05";
	String KLE_SUBJECT_EXAMPLE = "02.05.00";
}
