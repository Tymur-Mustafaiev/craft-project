package ai.craft.contentgenerationorchestrator.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public record IntroConclusionResponse(
        String introduction,
        String conclusion
) {
    @JsonCreator
    public IntroConclusionResponse(
            @JsonProperty("introduction") String introduction,
            @JsonProperty("conclusion") String conclusion
    ) {
        this.introduction = introduction;
        this.conclusion = conclusion;
    }
}
