package com.sap.ai.sdk.registry;

import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.sap.ai.sdk.context.registry.generated.model.DataDestinationStatus.ACTIVE;
import static com.sap.ai.sdk.context.registry.generated.model.DefinitionType.DOCUMENT;
import static com.sap.ai.sdk.context.registry.generated.model.HDLDataDestinationGetResponse.AdapterTypeEnum.FILE;
import static com.sap.ai.sdk.context.registry.generated.model.HDLDataDestinationGetResponse.TypeEnum.HDL;
import static com.sap.ai.sdk.context.registry.generated.model.TabularArtifactDetails.TypeEnum.PARQUET;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.sap.ai.sdk.context.registry.ContextRegistryClient;
import com.sap.ai.sdk.context.registry.generated.model.ContextSelectionStrategy;
import com.sap.ai.sdk.context.registry.generated.model.DocumentDefinition;
import com.sap.ai.sdk.context.registry.generated.model.GetDataDestination;
import com.sap.ai.sdk.context.registry.generated.model.GetDataDestinations;
import com.sap.ai.sdk.context.registry.generated.model.GetScenarioConfigurations;
import com.sap.ai.sdk.context.registry.generated.model.HDLDataDestinationGetResponse;
import com.sap.ai.sdk.context.registry.generated.model.ScenarioConfigurationObject;
import com.sap.ai.sdk.context.registry.generated.model.ScenarioConfigurationStatus;
import com.sap.ai.sdk.context.registry.generated.model.TabularArtifactDetails;
import com.sap.ai.sdk.context.registry.generated.model.TabularArtifactListResponse;
import com.sap.ai.sdk.context.registry.generated.model.TabularArtifactStatus;
import com.sap.ai.sdk.core.AiCoreService;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Accessor;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Cache;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import java.util.List;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WireMockTest
public class ContextRegistryUnitTest {
  private static ContextRegistryClient client;

  private static final String RESOURCE_GROUP = "default";
  private static final String DATA_DESTINATION_NAME = "ai-sdk-hdl-destination";
  private static final String ARTIFACT_NAME = "product-artifact-lowercase";
  private static final String ARTIFACT_PATH = "/data/product_data_hana_lowercase.parquet";
  private static final String SCENARIO_CONFIG_NAME = "product-prediction-scenario-lowercase";

  @BeforeEach
  void setup(final WireMockRuntimeInfo server) {
    val base = DefaultHttpDestination.builder(server.getHttpBaseUrl()).build();
    val service = new AiCoreService().withBaseDestination(base);
    client = new ContextRegistryClient(service);

    ApacheHttpClient5Accessor.setHttpClientCache(ApacheHttpClient5Cache.DISABLED);
  }

  @Test
  void testGetAllDataDestinations() {
    final GetDataDestinations response =
        client.dataDestinations().getAllDataDestinations(RESOURCE_GROUP);
    assertThat(response.getCount()).isEqualTo(1);
    final List<GetDataDestination> resources = response.getResources();
    assertThat(resources.size()).isEqualTo(1);
    final HDLDataDestinationGetResponse dataDestination =
        (HDLDataDestinationGetResponse) resources.get(0);
    assertThat(dataDestination.getName()).isEqualTo("ai-sdk-hdl-destination");
    assertThat(dataDestination.getType()).isEqualTo(HDL);
    assertThat(dataDestination.getDescription()).isEqualTo("HDL data destination for AI Core SDK");
    assertThat(dataDestination.getAdapterType()).isEqualTo(FILE);
    assertThat(dataDestination.getCreatedAt()).isEqualTo("2026-05-19T11:15:40.062350Z");
    assertThat(dataDestination.getUpdatedAt()).isEqualTo("2026-08-24T08:25:35.730000Z");
    assertThat(dataDestination.getLabels()).isEmpty();
    assertThat(dataDestination.getStatus()).isEqualTo(ACTIVE);
  }

  @Test
  void testGetAllTabularArtifacts() {
    final TabularArtifactListResponse response =
        client.tabularArtifacts().getAllTabularArtifacts(RESOURCE_GROUP);
    assertThat(response.getCount()).isEqualTo(1);
    final List<TabularArtifactDetails> resources = response.getResources();
    assertThat(resources.size()).isEqualTo(1);

    final TabularArtifactDetails artifact = resources.get(0);
    assertThat(artifact.getId()).isEqualTo("1abcd328-9701-4e21-822d-a7f93b12ce12");
    assertThat(artifact.getName()).isEqualTo(ARTIFACT_NAME);
    assertThat(artifact.getTenantId()).isEqualTo("94bbb59e-56ff-4cf3-9787-f6b28d5e565b");
    assertThat(artifact.getResourceGroupId()).isEqualTo(RESOURCE_GROUP);
    assertThat(artifact.getDataDestinationName()).isEqualTo(DATA_DESTINATION_NAME);
    assertThat(artifact.getVirtualTableName())
        .isEqualTo("v_fc09a120-360a-5364-b061-a43c2f3d07d3_product-artifact-lowercase");
    assertThat(artifact.getRemoteSourceName()).isEqualTo("rs_b745d23e_ff45_53db_9d66_3573fc42fc80");
    assertThat(artifact.getPath()).isEqualTo(ARTIFACT_PATH);
    assertThat(artifact.getType()).isEqualTo(PARQUET);
    assertThat(artifact.getStatus()).isEqualTo(TabularArtifactStatus.ACTIVE);
    assertThat(artifact.getErrorMessage()).isNull();
    assertThat(artifact.getMetadata()).isEmpty();
    assertThat(artifact.getCreatedAt()).isEqualTo("2026-05-22T06:48:54.858000Z");
    assertThat(artifact.getUpdatedAt()).isEqualTo("2026-08-24T08:25:42.036000Z");

    final var csnMetadata = artifact.getCsnMetadata();
    assertThat(csnMetadata).isNotNull();
    assertThat(csnMetadata.getEntityName()).isEqualTo("ProductEntity");
    assertThat(csnMetadata.getSelectedColumns())
        .containsExactly("product", "price", "date", "id", "salesgroup");

    final DocumentDefinition definition = (DocumentDefinition) csnMetadata.getDefinition();
    assertThat(definition.getDefinitionType()).isEqualTo(DOCUMENT);
    assertThat(definition.getDocument()).isNotNull();
  }

  @Test
  void testGetAllScenarioConfigurations() {
    final GetScenarioConfigurations response =
        client.scenarioConfiguration().getAllScenarioConfigurations(RESOURCE_GROUP);
    assertThat(response.getCount()).isEqualTo(1);
    final List<ScenarioConfigurationObject> resources = response.getResources();
    assertThat(resources.size()).isEqualTo(1);

    final ScenarioConfigurationObject scenario = resources.get(0);
    assertThat(scenario.getName()).isEqualTo(SCENARIO_CONFIG_NAME);
    assertThat(scenario.getDescription()).isNull();
    assertThat(scenario.getContextSelectionStrategy()).isEqualTo(ContextSelectionStrategy.RANDOM);
    assertThat(scenario.getTabularArtifacts()).hasSize(1);
    assertThat(scenario.getTabularArtifacts().get(0).getName()).isEqualTo(ARTIFACT_NAME);
    assertThat(scenario.getLabels()).isEmpty();
    assertThat(scenario.getStatus()).isEqualTo(ScenarioConfigurationStatus.ACTIVE);
    assertThat(scenario.getErrorMessage()).isNull();
    assertThat(scenario.getCreatedAt()).isEqualTo("2026-05-22T06:49:16.596000Z");
    assertThat(scenario.getUpdatedAt()).isEqualTo("2026-05-22T06:49:16.596000Z");
  }

  @Test
  void testCustomHeaders() {
    WireMock.stubFor(
        get(anyUrl())
            .withHeader("x-test-header", equalTo("test-value"))
            .willReturn(
                okJson(
                    """
                    {
                      "count": 0,
                      "resources": []
                    }
                    """)));

    val response =
        client
            .withHeader("x-test-header", "test-value")
            .dataDestinations()
            .getAllDataDestinations(RESOURCE_GROUP);
    assertThat(response.getCount()).isEqualTo(0);

    WireMock.verify(getRequestedFor(anyUrl()).withHeader("x-test-header", equalTo("test-value")));
  }
}
