package dk.digitalidentity.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import dk.digitalidentity.model.dto.tag.Tagable;
import dk.digitalidentity.model.entity.enums.ArchiveDuty;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ColorStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DPIACompletionStatus;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.enums.NextInspection;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentCompletionStatus;
import dk.digitalidentity.model.entity.interfaces.HasManagers;
import dk.digitalidentity.model.entity.interfaces.HasMultipleResponsibleUsers;
import dk.digitalidentity.model.entity.interfaces.Ownable;
import dk.digitalidentity.statistic.StatisticLabel;
import dk.digitalidentity.statistic.interfaces.StatisticEnabled;
import jakarta.annotation.Nullable;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.ResultCheckStyle;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.envers.RelationTargetAuditMode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "assets")
@Getter
@Setter
@ToString
@Audited
@SQLDelete(sql = "UPDATE assets SET deleted = true WHERE id=? and version=?", check = ResultCheckStyle.COUNT)
public class Asset extends Relatable implements HasMultipleResponsibleUsers, HasManagers, StatisticEnabled, Ownable, Tagable {

    @ManyToMany
    @JoinTable(
        name = "assets_responsible_users_mapping",
        joinColumns = { @JoinColumn(name = "asset_id") },
        inverseJoinColumns = { @JoinColumn(name = "user_uuid") }
    )
    @ToString.Exclude
    @JsonIgnore
    private List<User> responsibleUsers = new ArrayList<>();

    @Column
    private String description;

	@Column(nullable = false)
	@Enumerated(EnumType.STRING)
	private ContainsAITechnologyEnum aiStatus;

    @ManyToOne
    @JoinColumn(name = "asset_type", nullable = false)
	@Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private ChoiceValue assetType;

    @Column
    @Enumerated(EnumType.STRING)
    private DataProcessingAgreementStatus dataProcessingAgreementStatus;

    @Column
    @DateTimeFormat(pattern = "dd/MM-yyyy")
    private LocalDate dataProcessingAgreementDate;

    @Column
    private String dataProcessingAgreementLink;

	@Nullable
	@ManyToOne
	@JoinColumn(name = "supervisory_model")
	@Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
	private ChoiceValue supervisoryModel;

	@ManyToMany
	@JoinTable(
			name = "assets_additional_supervisory_models",
			joinColumns = { @JoinColumn(name = "asset_id") },
			inverseJoinColumns = { @JoinColumn(name = "choice_value_id") }
	)
	@ToString.Exclude
	@JsonIgnore
	@Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
	private Set<ChoiceValue> additionalSupervisoryModels = new HashSet<>();

    @Column
    @Enumerated(EnumType.STRING)
    private NextInspection nextInspection;

    @Column
    @DateTimeFormat(pattern = "dd/MM-yyyy")
    private LocalDate nextInspectionDate;

    @Column
    @Enumerated(EnumType.STRING)
    private AssetStatus assetStatus;

	@ManyToOne
	@JoinColumn(name = "asset_category")
	@Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
	private ChoiceValue assetCategory;

    @Column
    @Enumerated(EnumType.STRING)
    private Criticality criticality;

    @Column
    private boolean sociallyCritical;

    @Column
    private String emergencyPlanLink;

    @Column
    private String reEstablishmentPlanLink;

    @Nullable
    @ManyToOne
    private Supplier supplier;

    @Column
    private String contractLink;

    @Column
    @DateTimeFormat(pattern = "dd/MM-yyyy")
    private LocalDate contractDate;

    @Column
    @DateTimeFormat(pattern = "dd/MM-yyyy")
    private LocalDate contractTermination;

    @Column
    private String terminationNotice;

	@Column
	@Enumerated(EnumType.STRING)
	private ArchiveDuty archive = ArchiveDuty.UNDECIDED;

	@ToString.Exclude
	@EqualsAndHashCode.Exclude
	@OneToMany(orphanRemoval = true, mappedBy = "asset", cascade = CascadeType.ALL)
    @JsonIgnore
	@NotAudited
	private List<AssetSupplierMapping> suppliers = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "assets_users_mapping",
            joinColumns = { @JoinColumn(name = "asset_id") },
            inverseJoinColumns = { @JoinColumn(name = "user_uuid") }
    )
    @ToString.Exclude
    @JsonIgnore
    private List<User> managers = new ArrayList<>();

    @Override
    public RelationType getRelationType() {
        return RelationType.ASSET;
    }

    @Override
    public String getLocalizedEnumValues() {
        return (assetStatus != null ? assetStatus.getMessage() : "");
    }

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "data_processing_id", referencedColumnName = "id")
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private DataProcessing dataProcessing;

	@Column
	@Enumerated(EnumType.STRING)
	private ColorStatus assetMeasureStatus;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(orphanRemoval = true, mappedBy = "asset", cascade = CascadeType.ALL)
    @NotAudited
    private List<AssetMeasure> measures = new ArrayList<>();

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true, mappedBy = "asset")
    @NotAudited
    private TransferImpactAssessment tia;

    @Column
    private boolean dpiaOptOut = false;

    @Column
    private String dpiaOptOutReason;

	@Column
	private boolean active;

    @Column
    private boolean threatAssessmentOptOut = false;

    @Column
    private String threatAssessmentOptOutReason;

	@Column
	private boolean tiaOptOut = false;

	@Column
	private String tiaOptOutReason;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
	@ManyToMany(mappedBy = "assets", fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
	@JsonIgnore
    private List<DPIA> dpias = new ArrayList<>();

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(orphanRemoval = true, mappedBy = "asset", cascade = CascadeType.ALL)
    @NotAudited
    private List<AssetOversight> assetOversights = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "oversight_responsible_uuid")
    private User oversightResponsibleUser;

	@OneToMany(mappedBy = "asset", cascade = CascadeType.ALL, orphanRemoval = true)
	@ToString.Exclude
	@EqualsAndHashCode.Exclude
	@NotAudited
	private List<AssetProductLink> productLinks = new ArrayList<>();

	@ManyToMany
	@JoinTable(
			name = "assets_operation_responsible_users_mapping",
			joinColumns = { @JoinColumn(name = "asset_id") },
			inverseJoinColumns = { @JoinColumn(name = "user_uuid") }
	)
	@ToString.Exclude
	@JsonIgnore
	private List<User> operationResponsibleUsers = new ArrayList<>();

	@Override
	public String getManagerUuids() {
		return managers.stream().map(User::getUuid).collect(Collectors.joining(","));
	}

	@Override
	public String getResponsibleUserUuids() {
		return responsibleUsers.stream().map(User::getUuid).collect(Collectors.joining(","));
	}
	@ManyToMany
	@JoinTable(
			name = "assets_departments_mapping",
			joinColumns = { @JoinColumn(name = "asset_id") },
			inverseJoinColumns = { @JoinColumn(name = "ou_uuid") }
	)
	@Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
	private List<OrganisationUnit> departments;

	@ManyToMany(fetch = FetchType.LAZY, cascade = {CascadeType.PERSIST, CascadeType.MERGE, CascadeType.REFRESH, CascadeType.DETACH})
	@JoinTable(name = "asset_tag", joinColumns = { @JoinColumn(name = "asset_id") }, inverseJoinColumns = { @JoinColumn(name = "tag_id") })
	@Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
	private Set<Tag> tags = new HashSet<>();

	@Transient
	@Override
	public boolean isOwnedBy(User user) {
		return this.responsibleUsers.contains(user) || this.managers.contains(user);
	}

	/** Keeps the name of a link whose URL is still there, since the API and the KITOS sync only know the URLs. */
	public void replaceProductLinks(final List<String> urls) {
		final Map<String, String> namesByUrl = productLinks.stream()
				.filter(link -> link.getName() != null)
				.collect(Collectors.toMap(link -> AbstractLink.withScheme(link.getUrl()), AssetProductLink::getName, (first, second) -> first));
		productLinks.clear();
		urls.stream()
				.map(AbstractLink::withScheme)
				.filter(Objects::nonNull)
				.forEach(url -> productLinks.add(new AssetProductLink(null, url, namesByUrl.get(url), this)));
	}

	@StatisticLabel("Status for konsekvensanalyse")
	@Formula("(SELECT CASE " +
			"WHEN a.dpia_opt_out THEN 'OPTED_OUT' " +
			"WHEN EXISTS (SELECT 1 FROM dpia_asset da WHERE da.asset_id = id) THEN 'COMPLETED' " +
			"ELSE 'PENDING' " +
			"END " +
			"FROM assets a " +
			"WHERE a.id = id)")
	@Enumerated(EnumType.STRING)
	@NotAudited
	private DPIACompletionStatus dpiaCompletionStatus;

	@StatisticLabel("Status for risikovurdering")
	// one lookup per side so each uses its relation index; an OR across both sides made MariaDB scan the relations for every asset
	@Formula("(SELECT CASE " +
			"WHEN a.threat_assessment_opt_out THEN 'OPTED_OUT' " +
			"WHEN EXISTS (" +
			"SELECT 1 FROM relations r JOIN threat_assessments ta ON ta.id = r.relation_b_id " +
			"WHERE r.relation_a_type = 'ASSET' AND r.relation_b_type = 'THREAT_ASSESSMENT' AND r.relation_a_id = id AND ta.assessment IS NOT NULL" +
			") OR EXISTS (" +
			"SELECT 1 FROM relations r JOIN threat_assessments ta ON ta.id = r.relation_a_id " +
			"WHERE r.relation_b_type = 'ASSET' AND r.relation_a_type = 'THREAT_ASSESSMENT' AND r.relation_b_id = id AND ta.assessment IS NOT NULL" +
			") THEN 'COMPLETED' " +
			"ELSE 'PENDING' " +
			"END " +
			"FROM assets a " +
			"WHERE a.id = id)")
	@Enumerated(EnumType.STRING)
	@NotAudited
	private ThreatAssessmentCompletionStatus threatAssessmentCompletionStatus;
}
