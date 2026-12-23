/*
 * TabPFN Inference API
 * TabPFN makes predictions on tabular data in a single request. Each request to `POST /predict` fits on the training data in the body. Then it predicts the test data in the same body.  ## Sending a request  Send `application/json`. The predict route in the API reference has an example body.  A table is row-oriented or column-oriented. A row-oriented table is a list of rows. A column-oriented table is an object that maps each column name to its values. `y_train` is a flat list with one target for each training row.  For large tables, send `multipart/form-data` with Parquet tables to `POST /predict_parquet`. `POST /predict` also accepts `multipart/form-data`, with CSV or Parquet tables.  - Send `x_train`, `y_train` and `x_test` as file parts. `X_train` and `X_test`   are also accepted as part names. A file name is optional. - Give a Parquet part the content type `application/vnd.apache.parquet`, and a   CSV part `text/csv`. The content type decides how the container reads the   part. `POST /predict_parquet` rejects a part that is not Parquet. - A part without a content type, or with `application/octet-stream`, is read   as Parquet if its content is Parquet. `POST /predict` reads it as CSV if   it is not. - Send the rest of the body as JSON in a `request` part. Send this part as a   plain form field, not as a file. The container rejects a `request` file.  To compress a body, send it with `Content-Encoding: gzip`.  `task_config.task` is `classification` or `regression`. The task decides which `predict_params` apply. You cannot set some `tabpfn_config` fields on this container. The container rejects a request that sets one of these fields. It does not ignore the field.  The deployment selects the model. The container rejects a request whose `model_version` names another model.  ## Classification output types  | `output_type`      | `prediction`                                                | class labels in      | | ------------------ | ----------------------------------------------------------- | -------------------- | | `probas` (default) | one row per test row, one column per class                  | `metadata.classes`   | | `preds`            | one label per test row                                      | `metadata.classes`   | | `top_k`            | `{\"classes\": […], \"values\": [[…]], \"probabilities\": [[…]]}` | `prediction.classes` |  The classes are in ascending order and keep their original type.  With `top_k`, `values[j][i]` is a position in `prediction.classes`. To get the class, use `classes[values[j][i]]`. Each row lists the classes from the most probable to the least probable. If `top_k` is larger than the number of classes, each row lists all classes. The probabilities in a row add up to 1 only when the row lists all classes. `top_k` is required with this output type. The container rejects `top_k` with other output types.  ## Regression output types  `mean` (default), `median`, `mode`, `quantiles`, `main` (the point estimates and the quantiles), and `full`. Set `quantiles: [...]` to select the quantiles. If you do not set `quantiles`, the container uses the default list. `full` returns the full predicted distribution, so it accepts fewer rows.  ## Usage counts  Each successful response has a `usage` block. The counts are for the tables as you sent them, before preprocessing. You can calculate each count from the request body. For a multipart body, the counts are for the files as the container reads them. A CSV header row is not a row.  - `num_cells` is the total number of cells in the three tables. - `num_predictions` is one for each test row. The `output_type` does not change   this number. - `n_estimators` is the ensemble size that the request used.  Use `usage` for metering. Do not use `metadata` for metering. Its widths describe the table after preprocessing, which can remove or expand columns.  ## Size limits  The container rejects a request over one of these limits with `422`. Preprocessing can add columns, for example for text columns. The column and cell limits also apply to the table that preprocessing makes.  | Limit                           | `v4`           | | ------------------------------- | -------------- | | Training rows                   | 10,000,000     | | Columns                         | 20,000         | | Training cells (rows × columns) | 20,480,000,000 | | Test rows                       | 1,000,000      | | Test cells                      | 2,048,000,000  |  Each table can take at most 10 GiB in memory after the container reads it.  ## Data in your object store  The operator can let the container read tables from your object store. A JSON request can then give a table as `{\"url\": \"...\"}`, not as values. The URL is a presigned GET URL of a Parquet or CSV object:  ```json {   \"task_config\": { \"task\": \"classification\", \"tabpfn_config\": {} },   \"X_train\": { \"url\": \"https://store.example/bucket/x_train.parquet?X-Amz-Signature=...\" },   \"y_train\": { \"url\": \"https://store.example/bucket/y_train.parquet?X-Amz-Signature=...\" },   \"X_test\": { \"url\": \"https://store.example/bucket/x_test.parquet?X-Amz-Signature=...\" } } ```  The container has no credentials for the store. It reads only URLs on the hosts that the operator allows, and it does not follow a redirect. It does not write a URL to its log or to a response.  If the store refuses a URL (expired, forbidden or missing), the container returns `422`. If the store fails (`5xx`, throttling or no answer), the container returns `503`. Send the request again.  You can send `X_test` as values with training data by URL. Then `X_test` must use the column names of the stored tables (`{\"f0\": [...], \"f1\": [...]}`). A list of rows gives the columns by position only.  ## Request ids and errors  Each response has an `X-Request-Id` header, and each error body has a `trace_id`. Both give the id of the request in the container's log. Give this id when you report a problem.  To use your own id, send it in a header. The container uses the first of these headers that it finds: `Sentry-Trace`, `X-Cloud-Trace-Context`, `traceparent`, `X-Request-Id`, `b3` or `X-B3-TraceId`, and `X-Amzn-Trace-Id`. A trace id is 32 or 16 hex digits, or a UUID.  An `X-Request-Id` that is not a trace id is returned unchanged, and the log shows it next to an id that the container makes. This applies only to a value of 128 printable characters or fewer, with no spaces. The container ignores a different value.  An error body always has these three fields:  ```json {   \"message\": \"Invalid request. categorical_features_indices [99] do not name a column: the data has 4 columns, indexed from 0.\",   \"error_code\": \"USER_ERROR\",   \"trace_id\": \"0af7651916cd43dd8448eb211c80319c\" } ```  Use `error_code` in your code. `message` tells what is wrong with this request and what to do, and its text can change between releases. A `400`, `415` or `422` status with `USER_ERROR` always means that you must change the request before it can succeed.  | `error_code`               | Status | Cause                                                                   | What to do                                                                                 | | -------------------------- | ------ | ----------------------------------------------------------------------- | ------------------------------------------------------------------------------------------ | | `USER_ERROR`               | 400    | The request is malformed or names a value the endpoint does not accept. | Correct the field the message names and resend.                                            | | `REQUEST_VALIDATION_ERROR` | 422    | A field has the wrong type or shape.                                    | Correct the field the message names and resend.                                            | | `NOT_FOUND`                | 404    | The path does not exist on this deployment.                             | Use the predict path given in the release notes.                                           | | `CACHE_NOT_ENABLED`        | 400    | This deployment does not keep fitted models between requests.           | Send the training data with every request and do not set `fit_mode` or `context.model_id`. | | `OUT_OF_MEMORY`            | 413    | The request did not fit in the memory of the device it ran on.          | Retry once; if it repeats, send fewer rows or columns, or lower `n_estimators`.            | | `BUSY`                     | 503    | The deployment is at capacity.                                          | Retry after the interval in the `Retry-After` header.                                      | | `INTERNAL_ERROR`           | 500    | The container failed while serving the request.                         | Report the `trace_id` to your provider.                                                    |  A `413` with `USER_ERROR` means that the body is larger than the free memory of the container. Send fewer rows, or deploy on an instance with more memory.
 *
 *
 *
 * NOTE: This class is auto generated by OpenAPI Generator (https://openapi-generator.tech).
 * https://openapi-generator.tech
 * Do not edit the class manually.
 */

package com.sap.ai.sdk.foundationmodels.tabpfn.generated.model;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * What the request used. Use it for metering. The counts are for the tables as you sent them,
 * before preprocessing. You can calculate each count from the request body.
 * &#x60;metadata.test_set_num_cols&#x60; is different: it is the width after encoding.
 */
// CHECKSTYLE:OFF
public class InputUsage
// CHECKSTYLE:ON
{
  @JsonProperty("X_train")
  private TableUsage xTrain;

  @JsonProperty("y_train")
  private TableUsage yTrain;

  @JsonProperty("X_test")
  private TableUsage xTest;

  @JsonProperty("n_estimators")
  private Integer nEstimators;

  @JsonProperty("num_cells")
  private Integer numCells;

  @JsonProperty("num_predictions")
  private Integer numPredictions;

  @JsonAnySetter @JsonAnyGetter
  private final Map<String, Object> cloudSdkCustomFields = new LinkedHashMap<>();

  /** Default constructor for InputUsage. */
  protected InputUsage() {}

  /**
   * Set the xTrain of this {@link InputUsage} instance and return the same instance.
   *
   * @param xTrain Shape of &#x60;X_train&#x60; as you sent it. Zero when the request has no
   *     training data.
   * @return The same instance of this {@link InputUsage} class
   */
  @Nonnull
  public InputUsage xTrain(@Nonnull final TableUsage xTrain) {
    this.xTrain = xTrain;
    return this;
  }

  /**
   * Shape of &#x60;X_train&#x60; as you sent it. Zero when the request has no training data.
   *
   * @return xTrain The xTrain of this {@link InputUsage} instance.
   */
  @Nonnull
  public TableUsage getxTrain() {
    return xTrain;
  }

  /**
   * Set the xTrain of this {@link InputUsage} instance.
   *
   * @param xTrain Shape of &#x60;X_train&#x60; as you sent it. Zero when the request has no
   *     training data.
   */
  public void setxTrain(@Nonnull final TableUsage xTrain) {
    this.xTrain = xTrain;
  }

  /**
   * Set the yTrain of this {@link InputUsage} instance and return the same instance.
   *
   * @param yTrain Shape of &#x60;y_train&#x60; as you sent it. Zero when the request has no
   *     training data.
   * @return The same instance of this {@link InputUsage} class
   */
  @Nonnull
  public InputUsage yTrain(@Nonnull final TableUsage yTrain) {
    this.yTrain = yTrain;
    return this;
  }

  /**
   * Shape of &#x60;y_train&#x60; as you sent it. Zero when the request has no training data.
   *
   * @return yTrain The yTrain of this {@link InputUsage} instance.
   */
  @Nonnull
  public TableUsage getyTrain() {
    return yTrain;
  }

  /**
   * Set the yTrain of this {@link InputUsage} instance.
   *
   * @param yTrain Shape of &#x60;y_train&#x60; as you sent it. Zero when the request has no
   *     training data.
   */
  public void setyTrain(@Nonnull final TableUsage yTrain) {
    this.yTrain = yTrain;
  }

  /**
   * Set the xTest of this {@link InputUsage} instance and return the same instance.
   *
   * @param xTest Shape of &#x60;X_test&#x60; as you sent it.
   * @return The same instance of this {@link InputUsage} class
   */
  @Nonnull
  public InputUsage xTest(@Nonnull final TableUsage xTest) {
    this.xTest = xTest;
    return this;
  }

  /**
   * Shape of &#x60;X_test&#x60; as you sent it.
   *
   * @return xTest The xTest of this {@link InputUsage} instance.
   */
  @Nonnull
  public TableUsage getxTest() {
    return xTest;
  }

  /**
   * Set the xTest of this {@link InputUsage} instance.
   *
   * @param xTest Shape of &#x60;X_test&#x60; as you sent it.
   */
  public void setxTest(@Nonnull final TableUsage xTest) {
    this.xTest = xTest;
  }

  /**
   * Set the nEstimators of this {@link InputUsage} instance and return the same instance.
   *
   * @param nEstimators Ensemble size that the request used. Never null.
   * @return The same instance of this {@link InputUsage} class
   */
  @Nonnull
  public InputUsage nEstimators(@Nonnull final Integer nEstimators) {
    this.nEstimators = nEstimators;
    return this;
  }

  /**
   * Ensemble size that the request used. Never null.
   *
   * @return nEstimators The nEstimators of this {@link InputUsage} instance.
   */
  @Nonnull
  public Integer getnEstimators() {
    return nEstimators;
  }

  /**
   * Set the nEstimators of this {@link InputUsage} instance.
   *
   * @param nEstimators Ensemble size that the request used. Never null.
   */
  public void setnEstimators(@Nonnull final Integer nEstimators) {
    this.nEstimators = nEstimators;
  }

  /**
   * Set the numCells of this {@link InputUsage} instance and return the same instance. This field
   * is read-only in the API, but a setter is required for the step builder.
   *
   * @param numCells Total number of cells in the three tables.
   * @return The same instance of this {@link InputUsage} class
   */
  @Nonnull
  public InputUsage numCells(@Nonnull final Integer numCells) {
    this.numCells = numCells;
    return this;
  }

  /**
   * Total number of cells in the three tables.
   *
   * @return numCells The numCells of this {@link InputUsage} instance.
   */
  @Nonnull
  public Integer getNumCells() {
    return numCells;
  }

  /**
   * Set the numCells of this {@link InputUsage} instance. This field is read-only in the API, but a
   * setter is required for deserialization.
   *
   * @param numCells Total number of cells in the three tables.
   */
  public void setNumCells(@Nonnull final Integer numCells) {
    this.numCells = numCells;
  }

  /**
   * Set the numPredictions of this {@link InputUsage} instance and return the same instance. This
   * field is read-only in the API, but a setter is required for the step builder.
   *
   * @param numPredictions One for each test row. The &#x60;output_type&#x60; does not change this
   *     number.
   * @return The same instance of this {@link InputUsage} class
   */
  @Nonnull
  public InputUsage numPredictions(@Nonnull final Integer numPredictions) {
    this.numPredictions = numPredictions;
    return this;
  }

  /**
   * One for each test row. The &#x60;output_type&#x60; does not change this number.
   *
   * @return numPredictions The numPredictions of this {@link InputUsage} instance.
   */
  @Nonnull
  public Integer getNumPredictions() {
    return numPredictions;
  }

  /**
   * Set the numPredictions of this {@link InputUsage} instance. This field is read-only in the API,
   * but a setter is required for deserialization.
   *
   * @param numPredictions One for each test row. The &#x60;output_type&#x60; does not change this
   *     number.
   */
  public void setNumPredictions(@Nonnull final Integer numPredictions) {
    this.numPredictions = numPredictions;
  }

  /**
   * Get the names of the unrecognizable properties of the {@link InputUsage}.
   *
   * @return The set of properties names
   */
  @JsonIgnore
  @Nonnull
  public Set<String> getCustomFieldNames() {
    return cloudSdkCustomFields.keySet();
  }

  /**
   * Get the value of an unrecognizable property of this {@link InputUsage} instance.
   *
   * @deprecated Use {@link #toMap()} instead.
   * @param name The name of the property
   * @return The value of the property
   * @throws NoSuchElementException If no property with the given name could be found.
   */
  @Nullable
  @Deprecated
  public Object getCustomField(@Nonnull final String name) throws NoSuchElementException {
    if (!cloudSdkCustomFields.containsKey(name)) {
      throw new NoSuchElementException("InputUsage has no field with name '" + name + "'.");
    }
    return cloudSdkCustomFields.get(name);
  }

  /**
   * Get the value of all properties of this {@link InputUsage} instance including unrecognized
   * properties.
   *
   * @return The map of all properties
   */
  @JsonIgnore
  @Nonnull
  public Map<String, Object> toMap() {
    final Map<String, Object> declaredFields = new LinkedHashMap<>(cloudSdkCustomFields);
    if (xTrain != null) declaredFields.put("xTrain", xTrain);
    if (yTrain != null) declaredFields.put("yTrain", yTrain);
    if (xTest != null) declaredFields.put("xTest", xTest);
    if (nEstimators != null) declaredFields.put("nEstimators", nEstimators);
    if (numCells != null) declaredFields.put("numCells", numCells);
    if (numPredictions != null) declaredFields.put("numPredictions", numPredictions);
    return declaredFields;
  }

  /**
   * Set an unrecognizable property of this {@link InputUsage} instance. If the map previously
   * contained a mapping for the key, the old value is replaced by the specified value.
   *
   * @param customFieldName The name of the property
   * @param customFieldValue The value of the property
   */
  @JsonIgnore
  public void setCustomField(@Nonnull String customFieldName, @Nullable Object customFieldValue) {
    cloudSdkCustomFields.put(customFieldName, customFieldValue);
  }

  @Override
  public boolean equals(@Nullable final java.lang.Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    final InputUsage inputUsage = (InputUsage) o;
    return Objects.equals(this.cloudSdkCustomFields, inputUsage.cloudSdkCustomFields)
        && Objects.equals(this.xTrain, inputUsage.xTrain)
        && Objects.equals(this.yTrain, inputUsage.yTrain)
        && Objects.equals(this.xTest, inputUsage.xTest)
        && Objects.equals(this.nEstimators, inputUsage.nEstimators)
        && Objects.equals(this.numCells, inputUsage.numCells)
        && Objects.equals(this.numPredictions, inputUsage.numPredictions);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        xTrain, yTrain, xTest, nEstimators, numCells, numPredictions, cloudSdkCustomFields);
  }

  @Override
  @Nonnull
  public String toString() {
    final StringBuilder sb = new StringBuilder();
    sb.append("class InputUsage {\n");
    sb.append("    xTrain: ").append(toIndentedString(xTrain)).append("\n");
    sb.append("    yTrain: ").append(toIndentedString(yTrain)).append("\n");
    sb.append("    xTest: ").append(toIndentedString(xTest)).append("\n");
    sb.append("    nEstimators: ").append(toIndentedString(nEstimators)).append("\n");
    sb.append("    numCells: ").append(toIndentedString(numCells)).append("\n");
    sb.append("    numPredictions: ").append(toIndentedString(numPredictions)).append("\n");
    cloudSdkCustomFields.forEach((k, v) ->
        sb.append("    ").append(k).append(": ").append(toIndentedString(v)).append("\n"));
    sb.append("}");
    return sb.toString();
  }

  /**
   * Convert the given object to string with each line indented by 4 spaces (except the first line).
   */
  private String toIndentedString(final java.lang.Object o) {
    if (o == null) {
      return "null";
    }
    return o.toString().replace("\n", "\n    ");
  }

  /**
   * Create a type-safe, fluent-api builder object to construct a new {@link InputUsage} instance
   * with all required arguments.
   */
  public static Builder create() {
    return xTrain ->
        yTrain ->
            xTest ->
                nEstimators ->
                    numCells ->
                        numPredictions ->
                            new InputUsage()
                                .xTrain(xTrain)
                                .yTrain(yTrain)
                                .xTest(xTest)
                                .nEstimators(nEstimators)
                                .numCells(numCells)
                                .numPredictions(numPredictions);
  }

  /** Builder helper class. */
  public interface Builder {
    /**
     * Set the xTrain of this {@link InputUsage} instance.
     *
     * @param xTrain Shape of &#x60;X_train&#x60; as you sent it. Zero when the request has no
     *     training data.
     * @return The InputUsage builder.
     */
    Builder1 xTrain(@Nonnull final TableUsage xTrain);
  }

  /** Builder helper class. */
  public interface Builder1 {
    /**
     * Set the yTrain of this {@link InputUsage} instance.
     *
     * @param yTrain Shape of &#x60;y_train&#x60; as you sent it. Zero when the request has no
     *     training data.
     * @return The InputUsage builder.
     */
    Builder2 yTrain(@Nonnull final TableUsage yTrain);
  }

  /** Builder helper class. */
  public interface Builder2 {
    /**
     * Set the xTest of this {@link InputUsage} instance.
     *
     * @param xTest Shape of &#x60;X_test&#x60; as you sent it.
     * @return The InputUsage builder.
     */
    Builder3 xTest(@Nonnull final TableUsage xTest);
  }

  /** Builder helper class. */
  public interface Builder3 {
    /**
     * Set the nEstimators of this {@link InputUsage} instance.
     *
     * @param nEstimators Ensemble size that the request used. Never null.
     * @return The InputUsage builder.
     */
    Builder4 nEstimators(@Nonnull final Integer nEstimators);
  }

  /** Builder helper class. */
  public interface Builder4 {
    /**
     * Set the numCells of this {@link InputUsage} instance.
     *
     * @param numCells Total number of cells in the three tables.
     * @return The InputUsage builder.
     */
    Builder5 numCells(@Nonnull final Integer numCells);
  }

  /** Builder helper class. */
  public interface Builder5 {
    /**
     * Set the numPredictions of this {@link InputUsage} instance.
     *
     * @param numPredictions One for each test row. The &#x60;output_type&#x60; does not change this
     *     number.
     * @return The InputUsage instance.
     */
    InputUsage numPredictions(@Nonnull final Integer numPredictions);
  }
}
