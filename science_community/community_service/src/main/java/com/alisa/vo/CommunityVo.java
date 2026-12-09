package com.alisa.vo;

import lombok.Data;

@Data
public class CommunityVo {
    private String communityId;

    private String communityName;

    private String communityDescription;

    private String communityUrl;

    private String communityImageUrl;

    private String communityTag;
    private String visibility;
}
