package com.sap.ai.sdk.foundationmodels.tabpfn.generated.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequest;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequestPart;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import com.sap.cloud.sdk.cloudplatform.connectivity.Destination;
import com.sap.cloud.sdk.services.openapi.apache.apiclient.ApiClient;
import com.sap.cloud.sdk.services.openapi.apache.apiclient.BaseApi;
import com.sap.cloud.sdk.services.openapi.apache.apiclient.Pair;
import com.sap.cloud.sdk.services.openapi.apache.core.OpenApiRequestException;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * TabPFN Inference API in version v1.1.0.
 *
 * <p>TabPFN makes predictions on tabular data in a single request. Each request to `POST /predict`
 * fits on the training data in the body. Then it predicts the test data in the same body. ##
 * Sending a request Send `application/json`. The predict route in the API reference has an example
 * body. A table is row-oriented or column-oriented. A row-oriented table is a list of rows. A
 * column-oriented table is an object that maps each column name to its values. `y_train` is a flat
 * list with one target for each training row. For large tables, send `multipart/form-data` with
 * Parquet tables to `POST /predict_parquet`. `POST /predict` also accepts `multipart/form-data`,
 * with CSV or Parquet tables. - Send `x_train`, `y_train` and `x_test` as file parts. `X_train` and
 * `X_test` are also accepted as part names. A file name is optional. - Give a Parquet part the
 * content type `application/vnd.apache.parquet`, and a CSV part `text/csv`. The content type
 * decides how the container reads the part. `POST /predict_parquet` rejects a part that is not
 * Parquet. - A part without a content type, or with `application/octet-stream`, is read as Parquet
 * if its content is Parquet. `POST /predict` reads it as CSV if it is not. - Send the rest of the
 * body as JSON in a `request` part. Send this part as a plain form field, not as a file. The
 * container rejects a `request` file. To compress a body, send it with `Content-Encoding: gzip`.
 * `task_config.task` is `classification` or `regression`. The task decides which `predict_params`
 * apply. You cannot set some `tabpfn_config` fields on this container. The container rejects a
 * request that sets one of these fields. It does not ignore the field. The deployment selects the
 * model. The container rejects a request whose `model_version` names another model. ##
 * Classification output types | `output_type` | `prediction` | class labels in | |
 * ------------------ | ----------------------------------------------------------- |
 * -------------------- | | `probas` (default) | one row per test row, one column per class |
 * `metadata.classes` | | `preds` | one label per test row | `metadata.classes` | | `top_k` |
 * `{\"classes\": […], \"values\": [[…]], \"probabilities\": [[…]]}` | `prediction.classes` | The
 * classes are in ascending order and keep their original type. With `top_k`, `values[j][i]` is a
 * position in `prediction.classes`. To get the class, use `classes[values[j][i]]`. Each row lists
 * the classes from the most probable to the least probable. If `top_k` is larger than the number of
 * classes, each row lists all classes. The probabilities in a row add up to 1 only when the row
 * lists all classes. `top_k` is required with this output type. The container rejects `top_k` with
 * other output types. ## Regression output types `mean` (default), `median`, `mode`, `quantiles`,
 * `main` (the point estimates and the quantiles), and `full`. Set `quantiles: [...]` to select the
 * quantiles. If you do not set `quantiles`, the container uses the default list. `full` returns the
 * full predicted distribution, so it accepts fewer rows. ## Usage counts Each successful response
 * has a `usage` block. The counts are for the tables as you sent them, before preprocessing. You
 * can calculate each count from the request body. For a multipart body, the counts are for the
 * files as the container reads them. A CSV header row is not a row. - `num_cells` is the total
 * number of cells in the three tables. - `num_predictions` is one for each test row. The
 * `output_type` does not change this number. - `n_estimators` is the ensemble size that the request
 * used. Use `usage` for metering. Do not use `metadata` for metering. Its widths describe the table
 * after preprocessing, which can remove or expand columns. ## Size limits The container rejects a
 * request over one of these limits with `422`. Preprocessing can add columns, for example for text
 * columns. The column and cell limits also apply to the table that preprocessing makes. | Limit |
 * `v4` | | ------------------------------- | -------------- | | Training rows | 10,000,000 | |
 * Columns | 20,000 | | Training cells (rows × columns) | 20,480,000,000 | | Test rows | 1,000,000 |
 * | Test cells | 2,048,000,000 | Each table can take at most 10 GiB in memory after the container
 * reads it. ## Data in your object store The operator can let the container read tables from your
 * object store. A JSON request can then give a table as `{\"url\": \"...\"}`, not as values. The
 * URL is a presigned GET URL of a Parquet or CSV object: ```json { \"task_config\": { \"task\":
 * \"classification\", \"tabpfn_config\": {} }, \"X_train\": { \"url\":
 * \"https://store.example/bucket/x_train.parquet?X-Amz-Signature=...\" }, \"y_train\": { \"url\":
 * \"https://store.example/bucket/y_train.parquet?X-Amz-Signature=...\" }, \"X_test\": { \"url\":
 * \"https://store.example/bucket/x_test.parquet?X-Amz-Signature=...\" } } ``` The container has no
 * credentials for the store. It reads only URLs on the hosts that the operator allows, and it does
 * not follow a redirect. It does not write a URL to its log or to a response. If the store refuses
 * a URL (expired, forbidden or missing), the container returns `422`. If the store fails (`5xx`,
 * throttling or no answer), the container returns `503`. Send the request again. You can send
 * `X_test` as values with training data by URL. Then `X_test` must use the column names of the
 * stored tables (`{\"f0\": [...], \"f1\": [...]}`). A list of rows gives the columns by position
 * only. ## Request ids and errors Each response has an `X-Request-Id` header, and each error body
 * has a `trace_id`. Both give the id of the request in the container's log. Give this id when you
 * report a problem. To use your own id, send it in a header. The container uses the first of these
 * headers that it finds: `Sentry-Trace`, `X-Cloud-Trace-Context`, `traceparent`, `X-Request-Id`,
 * `b3` or `X-B3-TraceId`, and `X-Amzn-Trace-Id`. A trace id is 32 or 16 hex digits, or a UUID. An
 * `X-Request-Id` that is not a trace id is returned unchanged, and the log shows it next to an id
 * that the container makes. This applies only to a value of 128 printable characters or fewer, with
 * no spaces. The container ignores a different value. An error body always has these three fields:
 * ```json { \"message\": \"Invalid request. categorical_features_indices [99] do not name a column:
 * the data has 4 columns, indexed from 0.\", \"error_code\": \"USER_ERROR\", \"trace_id\":
 * \"0af7651916cd43dd8448eb211c80319c\" } ``` Use `error_code` in your code. `message` tells what is
 * wrong with this request and what to do, and its text can change between releases. A `400`, `415`
 * or `422` status with `USER_ERROR` always means that you must change the request before it can
 * succeed. | `error_code` | Status | Cause | What to do | | -------------------------- | ------ |
 * ----------------------------------------------------------------------- |
 * ------------------------------------------------------------------------------------------ | |
 * `USER_ERROR` | 400 | The request is malformed or names a value the endpoint does not accept. |
 * Correct the field the message names and resend. | | `REQUEST_VALIDATION_ERROR` | 422 | A field
 * has the wrong type or shape. | Correct the field the message names and resend. | | `NOT_FOUND` |
 * 404 | The path does not exist on this deployment. | Use the predict path given in the release
 * notes. | | `CACHE_NOT_ENABLED` | 400 | This deployment does not keep fitted models between
 * requests. | Send the training data with every request and do not set `fit_mode` or
 * `context.model_id`. | | `OUT_OF_MEMORY` | 413 | The request did not fit in the memory of the
 * device it ran on. | Retry once; if it repeats, send fewer rows or columns, or lower
 * `n_estimators`. | | `BUSY` | 503 | The deployment is at capacity. | Retry after the interval in
 * the `Retry-After` header. | | `INTERNAL_ERROR` | 500 | The container failed while serving the
 * request. | Report the `trace_id` to your provider. | A `413` with `USER_ERROR` means that the
 * body is larger than the free memory of the container. Send fewer rows, or deploy on an instance
 * with more memory.
 */
public class TabPfnApi extends BaseApi {

  /**
   * Instantiates this API class to invoke operations on the TabPFN Inference API.
   *
   * @param httpDestination The destination that API should be used with
   */
  public TabPfnApi(@Nonnull final Destination httpDestination) {
    super(httpDestination);
  }

  /**
   * Instantiates this API class to invoke operations on the TabPFN Inference API based on a given
   * {@link ApiClient}.
   *
   * @param apiClient ApiClient to invoke the API on
   */
  public TabPfnApi(@Nonnull final ApiClient apiClient) {
    super(apiClient);
  }

  /**
   * Creates a new API instance with additional default headers.
   *
   * @param defaultHeaders Additional headers to include in all requests
   * @return A new API instance with the combined headers
   */
  public TabPfnApi withDefaultHeaders(@Nonnull final Map<String, String> defaultHeaders) {
    final var api = new TabPfnApi(apiClient);
    api.defaultHeaders.putAll(this.defaultHeaders);
    api.defaultHeaders.putAll(defaultHeaders);
    return api;
  }

  /**
   * Fit on Parquet tables and predict
   *
   * <p>
   *
   * <p><b>200</b> - The prediction.
   *
   * <p><b>400</b> - The container cannot use the body: * The container cannot parse the body. * The
   * body has no &#x60;task_config&#x60; or no &#x60;X_test&#x60;. * A &#x60;task_config&#x60; value
   * is not valid. * The body is compressed but is not valid gzip. * &#x60;fit_mode&#x60; is
   * &#x60;fit_with_cache&#x60;. This container does not keep fits.
   *
   * <p><b>413</b> - The body, after decompression, is larger than the container accepts.
   *
   * <p><b>415</b> - The body is not multipart form data, its &#x60;Content-Encoding&#x60; is not
   * &#x60;gzip&#x60;, or a file part is not Parquet.
   *
   * <p><b>422</b> - The request is not valid: * A field has a value that is not valid. *
   * &#x60;X_train&#x60; or &#x60;y_train&#x60; is missing. * The request sets a field that you
   * cannot set on this container. * The data or the requested output is larger than the container
   * accepts. * &#x60;model_version&#x60; names a model other than the one the deployment selects.
   *
   * <p><b>500</b> - The prediction failed in the container.
   *
   * <p><b>503</b> - The container cannot serve the request now. Retry the request later. * The
   * container is at its request limit. * No device became free in time.
   *
   * @param request (required) The rest of the body, as JSON. Send it as a plain form field, not as
   *     a file.
   * @param xTest (required) Features to predict, as Parquet.
   * @param xTrain (optional) Training features, as Parquet.
   * @param yTrain (optional) Training targets, as Parquet with one column.
   * @return PredictResponse
   * @throws OpenApiRequestException if an error occurs while attempting to invoke the API
   */
  @Nonnull
  public PredictResponse handleParquetPredictParquetPost(
      @Nonnull final PredictRequestPart request,
      @Nonnull final File xTest,
      @Nullable final File xTrain,
      @Nullable final File yTrain)
      throws OpenApiRequestException {

    // verify the required parameter 'request' is set
    if (request == null) {
      throw new OpenApiRequestException(
              "Missing the required parameter 'request' when calling handleParquetPredictParquetPost")
          .statusCode(400);
    }

    // verify the required parameter 'xTest' is set
    if (xTest == null) {
      throw new OpenApiRequestException(
              "Missing the required parameter 'xTest' when calling handleParquetPredictParquetPost")
          .statusCode(400);
    }

    // create path and map variables
    final String localVarPath = "/predict_parquet";

    final StringJoiner localVarQueryStringJoiner = new StringJoiner("&");
    final List<Pair> localVarQueryParams = new ArrayList<Pair>();
    final List<Pair> localVarCollectionQueryParams = new ArrayList<Pair>();
    final Map<String, String> localVarHeaderParams = new HashMap<String, String>(defaultHeaders);
    final Map<String, Object> localVarFormParams = new HashMap<String, Object>();

    if (request != null) localVarFormParams.put("request", request);
    if (xTrain != null) localVarFormParams.put("x_train", xTrain);
    if (yTrain != null) localVarFormParams.put("y_train", yTrain);
    if (xTest != null) localVarFormParams.put("x_test", xTest);

    final String[] localVarAccepts = {"application/json"};
    final String localVarAccept = ApiClient.selectHeaderAccept(localVarAccepts);
    final String[] localVarContentTypes = {"multipart/form-data"};
    final String localVarContentType = ApiClient.selectHeaderContentType(localVarContentTypes);

    final TypeReference<PredictResponse> localVarReturnType =
        new TypeReference<PredictResponse>() {};

    return apiClient.invokeAPI(
        localVarPath,
        "POST",
        localVarQueryParams,
        localVarCollectionQueryParams,
        localVarQueryStringJoiner.toString(),
        null,
        localVarHeaderParams,
        localVarFormParams,
        localVarAccept,
        localVarContentType,
        localVarReturnType);
  }

  /**
   * Fit on Parquet tables and predict
   *
   * <p>
   *
   * <p><b>200</b> - The prediction.
   *
   * <p><b>400</b> - The container cannot use the body: * The container cannot parse the body. * The
   * body has no &#x60;task_config&#x60; or no &#x60;X_test&#x60;. * A &#x60;task_config&#x60; value
   * is not valid. * The body is compressed but is not valid gzip. * &#x60;fit_mode&#x60; is
   * &#x60;fit_with_cache&#x60;. This container does not keep fits.
   *
   * <p><b>413</b> - The body, after decompression, is larger than the container accepts.
   *
   * <p><b>415</b> - The body is not multipart form data, its &#x60;Content-Encoding&#x60; is not
   * &#x60;gzip&#x60;, or a file part is not Parquet.
   *
   * <p><b>422</b> - The request is not valid: * A field has a value that is not valid. *
   * &#x60;X_train&#x60; or &#x60;y_train&#x60; is missing. * The request sets a field that you
   * cannot set on this container. * The data or the requested output is larger than the container
   * accepts. * &#x60;model_version&#x60; names a model other than the one the deployment selects.
   *
   * <p><b>500</b> - The prediction failed in the container.
   *
   * <p><b>503</b> - The container cannot serve the request now. Retry the request later. * The
   * container is at its request limit. * No device became free in time.
   *
   * @param request The rest of the body, as JSON. Send it as a plain form field, not as a file.
   * @param xTest Features to predict, as Parquet.
   * @return PredictResponse
   * @throws OpenApiRequestException if an error occurs while attempting to invoke the API
   */
  @Nonnull
  public PredictResponse handleParquetPredictParquetPost(
      @Nonnull final PredictRequestPart request, @Nonnull final File xTest)
      throws OpenApiRequestException {
    return handleParquetPredictParquetPost(request, xTest, null, null);
  }

  /**
   * Fit on the training data and predict the test data
   *
   * <p>
   *
   * <p><b>200</b> - The prediction.
   *
   * <p><b>400</b> - The container cannot use the body: * The container cannot parse the body. * The
   * body has no &#x60;task_config&#x60; or no &#x60;X_test&#x60;. * A &#x60;task_config&#x60; value
   * is not valid. * The body is compressed but is not valid gzip. * &#x60;fit_mode&#x60; is
   * &#x60;fit_with_cache&#x60;. This container does not keep fits.
   *
   * <p><b>413</b> - The body, after decompression, is larger than the container accepts.
   *
   * <p><b>415</b> - The body is not JSON or multipart form data, its &#x60;Content-Encoding&#x60;
   * is not &#x60;gzip&#x60;, or a file part is not CSV or Parquet.
   *
   * <p><b>422</b> - The request is not valid: * A field has a value that is not valid. *
   * &#x60;X_train&#x60; or &#x60;y_train&#x60; is missing. * The request sets a field that you
   * cannot set on this container. * The data or the requested output is larger than the container
   * accepts. * &#x60;model_version&#x60; names a model other than the one the deployment selects.
   *
   * <p><b>500</b> - The prediction failed in the container.
   *
   * <p><b>503</b> - The container cannot serve the request now. Retry the request later. * The
   * container is at its request limit. * No device became free in time.
   *
   * @param predictRequest The value for the parameter predictRequest
   * @return PredictResponse
   * @throws OpenApiRequestException if an error occurs while attempting to invoke the API
   */
  @Nonnull
  public PredictResponse handlePredictPost(@Nonnull final PredictRequest predictRequest)
      throws OpenApiRequestException {

    // verify the required parameter 'predictRequest' is set
    if (predictRequest == null) {
      throw new OpenApiRequestException(
              "Missing the required parameter 'predictRequest' when calling handlePredictPost")
          .statusCode(400);
    }

    // create path and map variables
    final String localVarPath = "/predict";

    final StringJoiner localVarQueryStringJoiner = new StringJoiner("&");
    final List<Pair> localVarQueryParams = new ArrayList<Pair>();
    final List<Pair> localVarCollectionQueryParams = new ArrayList<Pair>();
    final Map<String, String> localVarHeaderParams = new HashMap<String, String>(defaultHeaders);
    final Map<String, Object> localVarFormParams = new HashMap<String, Object>();

    final String[] localVarAccepts = {"application/json"};
    final String localVarAccept = ApiClient.selectHeaderAccept(localVarAccepts);
    final String[] localVarContentTypes = {"application/json", "multipart/form-data"};
    final String localVarContentType = ApiClient.selectHeaderContentType(localVarContentTypes);

    final TypeReference<PredictResponse> localVarReturnType =
        new TypeReference<PredictResponse>() {};

    return apiClient.invokeAPI(
        localVarPath,
        "POST",
        localVarQueryParams,
        localVarCollectionQueryParams,
        localVarQueryStringJoiner.toString(),
        predictRequest,
        localVarHeaderParams,
        localVarFormParams,
        localVarAccept,
        localVarContentType,
        localVarReturnType);
  }
}
