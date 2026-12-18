package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Error")
public class ErrorEO {
    private OffsetDateTime timestamp;
    private int status;
    private String error;
    private String path;
    @Schema(description = "On status 422, the fields the request tried to change or maintain, which another system maintains or OS2kitos writes")
    private List<AssetFieldEO> lockedFields;
}
