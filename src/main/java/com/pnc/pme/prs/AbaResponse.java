package com.pnc.pme.prs;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Stand-in for the PRS shared ABAResponse (paginated content list).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AbaResponse {
    private List<Aba> content;
    private long totalElements;
}
