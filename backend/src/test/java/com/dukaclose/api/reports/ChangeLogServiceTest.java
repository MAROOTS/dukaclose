package com.dukaclose.api.reports;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dukaclose.api.audit.AuditKind;
import com.dukaclose.api.audit.ChangeLogService;
import com.dukaclose.api.support.AbstractApiTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The two rules the change log enforces on whoever writes to it. Both refuse before anything is written. */
class ChangeLogServiceTest extends AbstractApiTest {

    @Autowired ChangeLogService changeLog;

    @Test
    void anEventThatIsAlreadyARecordIsNotAChange() {
        assertThatThrownBy(() -> changeLog.record(UUID.randomUUID(), null, AuditKind.SALE_RECORDED, "SALE",
                UUID.randomUUID(), UUID.randomUUID(), null, ChangeLogService.map("total", 100)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("SALE_RECORDED is not a change-log kind");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void aChangeIsOnlyLoggedInsideTheTransactionThatMakesIt() {
        assertThatThrownBy(() -> changeLog.record(UUID.randomUUID(), null, AuditKind.ITEM_CREATED, "ITEM",
                UUID.randomUUID(), UUID.randomUUID(), null, ChangeLogService.map("name", "Salt")))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
