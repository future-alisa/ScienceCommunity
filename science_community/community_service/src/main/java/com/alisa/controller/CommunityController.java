package com.alisa.controller;

import com.alisa.model.Community;
import com.alisa.service.CommunityAccessService;
import com.alisa.service.CommunityService;
import com.alisa.util.Result;
import com.alisa.vo.CommunityVo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/community")
public class CommunityController {

    @Autowired
    private CommunityService communityService;

    @Autowired
    private CommunityAccessService access;

    @GetMapping("/getAll")
    public Result<List<Community>> getAll() {
        var data = communityService.getAll();
        return new Result<>(data);
    }

    @GetMapping("/getAllByUser")
    public Result<List<Community>> getAllByUser() {
        var userId = access.userId();
        var data = communityService.getAllByUser(userId);
        return new Result<>(data);
    }

    @GetMapping("/getAllByTag/{tagName}")
    public Result<List<CommunityVo>> getAllWithTag(@PathVariable String tagName) {
        var data = communityService.getAllWithTag(tagName);
        return new Result<>(data);
    }

    @GetMapping("/{id}")
    public Result<Community> getById(@PathVariable String id) {
        var data = communityService.getById(id);
        return new Result<>(data);
    }

    @PostMapping("/upsert")
    public Result<Integer> upsert(@RequestBody Community community) {
        var count = communityService.upsert(community);
        return new Result<Integer>(count);
    }

    @PostMapping("/{id}/cover")
    public Result<Integer> updateCover(@PathVariable String id, @RequestBody java.util.Map<String, String> body) {
        return new Result<>(communityService.updateCover(id, body.get("url")));
    }

    @PutMapping("/{id}/visibility")
    public Result<Integer> updateVisibility(@PathVariable String id, @RequestBody java.util.Map<String, String> body) {
        return new Result<>(communityService.updateVisibility(id, body.get("visibility")));
    }

    @PutMapping("/{id}/tags")
    public Result<Integer> updateTags(@PathVariable String id, @RequestBody List<String> tags) {
        return new Result<>(communityService.updateTags(id, tags));
    }

    @PostMapping("/batch-upsert")
    public Result<Integer> batchUpsert(@RequestBody List<Community> list) {
        var count = communityService.batchUpsert(list);
        return new Result<>(count);
    }

    @DeleteMapping("/batch-delete")
    public Result<Integer> batchDelete(@RequestBody List<String> ids) {
        var count = communityService.batchDelete(ids);
        return new Result<>(count);
    }
}
