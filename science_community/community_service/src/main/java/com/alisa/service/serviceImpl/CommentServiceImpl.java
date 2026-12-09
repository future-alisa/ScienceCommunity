package com.alisa.service.serviceImpl;

import com.alisa.mapper.CommentMapper;
import com.alisa.model.Comment;
import com.alisa.service.CommentService;
import com.alisa.service.CommunityAccessService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CommentServiceImpl implements CommentService {

    @Autowired
    private CommentMapper commentMapper;

    @Autowired private CommunityAccessService access;

    @Override
    public List<Comment> getAll() {
        return commentMapper.selectByExample(null).stream().filter(row -> readable(row)).toList();
    }

    @Override
    public Comment getById(String id) {
        var row = commentMapper.selectByPrimaryKey(id);
        return row != null && readable(row) ? row : null;
    }

    @Autowired private com.alisa.mapper.MessageMapper messages;

    private boolean readable(Comment row) {
        var message = messages.selectByPrimaryKey(row.getMessageId());
        return message != null && access.canReadChannel(message.getMessageChannelId());
    }

    @Override
    public int create(Comment model) {
        return commentMapper.insert(model);
    }

    @Override
    public int update(Comment model) {
        return commentMapper.updateByPrimaryKey(model);
    }

    @Override
    public int delete(String id) {
        return commentMapper.deleteByPrimaryKey(id);
    }
    @Override
    public int upsert(Comment model) {
        return commentMapper.upsert(model);
    }

    @Override
    public int batchUpsert(List<Comment> list) {
        return commentMapper.batchUpsert(list);
    }

    @Override
    public int batchDelete(List<String> ids) {
        return commentMapper.batchDelete(ids);
    }
}