package com.example.fpvfleet.audit;

import org.hibernate.envers.RevisionListener;

public class FleetRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        ((FleetRevision) revisionEntity).setUsername(CurrentAuditor.resolve());
    }
}
