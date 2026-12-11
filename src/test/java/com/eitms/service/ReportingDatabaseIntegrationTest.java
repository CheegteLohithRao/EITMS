package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.AccountDao;
import com.eitms.model.ReportFilter;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Read-only smoke coverage against the explicitly configured validation database. */
class ReportingDatabaseIntegrationTest {
    @Test void reportQueriesAndXlsxExportWorkAgainstConfiguredValidationSchema()throws Exception{
        var provider=DatabaseConnectionProvider.fromEnvironment();
        Assumptions.assumeTrue(provider.isConfigured(),"No local validation DB configuration is available.");
        var accounts=new AccountDao(provider);
        var admin=accounts.findActiveUser(1L).orElse(null);
        Assumptions.assumeTrue(admin!=null,"Validation administrator fixture is unavailable.");
        var access=accounts.loadAccessContext(admin.getUserId());
        Assumptions.assumeTrue(access.hasOrganizationRole("ADMIN"),"Fixture is not an organization administrator.");
        var reports=new ReportingService(provider);
        var filter=ReportFilter.of(null,null,null,null,null,null,null);
        var result=reports.dashboard(admin,access,filter);
        assertTrue(result.total()>=0);
        assertNotNull(reports.page(admin,access,filter,1));
        byte[] xlsx=reports.export(admin,access,filter);
        assertTrue(xlsx.length>1000);
        assertEquals((byte)0x50,xlsx[0]);assertEquals((byte)0x4b,xlsx[1]);
    }
}
