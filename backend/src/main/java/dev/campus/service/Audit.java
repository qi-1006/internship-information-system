package dev.campus.service;

import dev.campus.mapper.EventMapper;
import dev.campus.entity.Event;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

@Service @RequiredArgsConstructor
public class Audit {
    private final EventMapper events;

    public void log(Long actor,String action,String type,Long target,String before,String after) {
        Event event=new Event();
        event.actorId=actor;
        event.action=action;
        event.targetType=type;
        event.targetId=target;
        event.fromStatus=before;
        event.toStatus=after;
        events.insert(event);
    }
}
