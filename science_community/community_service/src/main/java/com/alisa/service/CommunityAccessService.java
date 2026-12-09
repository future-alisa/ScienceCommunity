package com.alisa.service;

import com.alisa.dto.CommunityUserFilter;
import com.alisa.mapper.ChannelMapper;
import com.alisa.mapper.CommunityMapper;
import com.alisa.mapper.CommunityUserMapper;
import com.alisa.mapper.DocumentMapper;
import com.alisa.mapper.ManagementMapper;
import com.alisa.model.Community;
import com.alisa.model.CommunityUser;
import com.alisa.model.UserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class CommunityAccessService {
    @Autowired private CommunityUserMapper members;
    @Autowired private ManagementMapper management;

    public String optionalUserId() {
        var context = UserContext.get();
        return context == null || context.getUserId() == null ? "" : context.getUserId();
    }

    public String userId() {
        String id = optionalUserId();
        if (id.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        return id;
    }

    public List<CommunityUser> memberships() {
        var filter = new CommunityUserFilter();
        filter.createCriteria().andUserIdEqualTo(userId());
        return members.selectByExample(filter);
    }

    @Autowired private CommunityMapper communities;
    @Autowired private DocumentMapper documents;
    @Autowired private ChannelMapper channels;

    public boolean canReadDocument(String documentId) {
        var document = documents.selectByPrimaryKey(documentId);
        return document != null && canRead(document.getDocumentCommunityId());
    }

    public boolean canReadChannel(String channelId) {
        var channel = channels.selectByPrimaryKey(channelId);
        return channel != null && canRead(channel.getChannelCommunityId());
    }

    public boolean canRead(String communityId) {
        var community = communities.selectByPrimaryKey(communityId);
        return community != null && canRead(community);
    }

    public boolean canRead(Community community) {
        return !"private".equals(community.getVisibility())
            || (!optionalUserId().isBlank() && membership(community.getCommunityId()) != null);
    }

    public void requireReadable(String communityId) {
        if (!canRead(communityId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "社区不存在或你没有访问权限");
    }

    public void requirePublicJoin(String communityId) {
        var community = communities.selectByPrimaryKey(communityId);
        if (community == null || "private".equals(community.getVisibility()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "私有社区由管理员添加成员");
    }

    public CommunityUser membership(String communityId) {
        if (communityId == null || communityId.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择社区");
        var filter = new CommunityUserFilter();
        filter.createCriteria().andCommunityIdEqualTo(communityId).andUserIdEqualTo(userId());
        return members.selectByExample(filter).stream().findFirst().orElse(null);
    }

    public CommunityUser requireMember(String communityId) {
        var member = membership(communityId);
        if (member == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请先加入该社区");
        return member;
    }

    public String role(CommunityUser member) {
        return member == null ? "" : management.roleName(member.getCommunityRoleId());
    }

    public boolean isManager(String communityId) {
        String role = role(membership(communityId));
        return "owner".equals(role) || "admin".equals(role);
    }

    public void requireManager(String communityId) {
        if (!isManager(communityId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要社区管理员权限");
    }

    public void lock(String communityId) {
        userId();
        if (communityId == null || communityId.isBlank() || management.lockCommunity(communityId) == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "社区不存在");
    }

    public String roleId(String name) {
        String id = management.roleId(name);
        if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "社区角色未配置");
        return id;
    }
}
