package com.alisa.service;

import com.alisa.model.Community;
import com.alisa.vo.CommunityVo;

import java.util.List;

public interface CommunityService {
    List<Community> getAll();

    List<Community> getAllByUser(String userId);

    Community getById(String id);

    int create(Community model);

    int update(Community model);
    int updateVisibility(String id, String visibility);

    int updateTags(String id, List<String> names);

    int updateCover(String communityId, String url);

    int delete(String id);

    int upsert(Community model);

    int batchUpsert(List<Community> list);

    int batchDelete(List<String> ids);

    List<CommunityVo> getAllWithTag(String tagName);
}
