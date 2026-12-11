package dk.digitalidentity.model.entity.grid;

import java.time.LocalDate;
import java.util.Set;

import dk.digitalidentity.model.entity.Task;
import org.hibernate.annotations.Immutable;

import dk.digitalidentity.config.DBSAssetSetConverter;
import dk.digitalidentity.model.entity.DBSAsset;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.ColorStatus;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "view_gridjs_dbs_oversights")
@Getter
@Setter
@Immutable
public class DBSOversightGrid {
	@Id
	private Long id;

	@Column
	private String name;

    @Column
    private String supplier;

    @Column
    private Long supplierId;

	@Column(name = "supervisory_model")
	private String primarySupervisoryModel;

	// Filternøglen ligger i brugernes gemte grid-tilstand, så den beholder navnet
	@Column(name = "supervisory_models")
	private String supervisoryModel;

	@Column(name = "last_inspection_supervision_model")
	private String lastInspectionSupervisionModel;

	@Column
	@Enumerated(EnumType.STRING)
	private DataProcessingAgreementStatus dataProcessingAgreementStatus;

	@Column
	private Integer dataProcessingAgreementStatusOrder;

	@Column
	private LocalDate dataProcessingAgreementDate;

	@Column
	private LocalDate dataProcessingAgreementDateOrder;

	@Column
	private String dataProcessingAgreementLink;

	@Column
	private String dataProcessingAgreementLinkOrder;

    @Column
    @Convert(converter = DBSAssetSetConverter.class)
    private Set<DBSAsset> dbsAssets;

    @Column(name = "dbs_asset_names")
    private String dbsAssetNames;

    @ManyToOne
    @JoinColumn(name = "oversight_responsible_uuid")
    private User oversightResponsible;

	@Column
	private LocalDate lastInspection;

	@Column
	@Enumerated(EnumType.STRING)
	private ColorStatus lastInspectionStatus;

    @ManyToOne
    @JoinColumn(name = "outstanding_task_id")
    private Task outstandingTask;

	@Column
	private String localizedEnums;
}
