package com.docs.CoEditing.messaging;

import com.docs.CoEditing.model.DocOperationEvent;

public interface OperationDispatcher {
    void dispatch(DocOperationEvent event);
}
