package io.github.cobol_cics_address_structuring.legacy_mainframe_project.infrastructure;

import io.github.cobol_cics_address_structuring.legacy_mainframe_project.domain.LegacyCustomer;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CicsCustomerSourceTest {

    @Test
    void mapsCustomersAndFollowsNextKeyUntilLastPage() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://cics/customers");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://cics/customers?count=2")).andRespond(withSuccess("""
                {"next":"C0000003","count":2,"customers":[
                  {"id":"C0000001","name":"Max Fuchs","line1":"Burggasse 14","line2":"90402 Nürnberg","line3":" "},
                  {"id":"C0000002","name":"Sophie Krause","line1":"Buchen Straße 9","line2":"45127 Essen","line3":" "}]}""",
                MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://cics/customers?from=C0000003&count=2")).andRespond(withSuccess("""
                {"next":" ","count":1,"customers":[
                  {"id":"C0000003","name":"Ursula Lange","line1":"Mühlenweg 234","line2":"99423 Weimar","line3":" "}]}""",
                MediaType.APPLICATION_JSON));

        List<LegacyCustomer> customers = new CicsCustomerSource(builder.build(), 2).customers().toList();

        assertThat(customers).extracting(LegacyCustomer::cliId).containsExactly("C0000001", "C0000002", "C0000003");
        assertThat(customers.getFirst())
                .isEqualTo(new LegacyCustomer("C0000001", "Max Fuchs", "Burggasse 14", "90402 Nürnberg", " "));
        server.verify();
    }
}
