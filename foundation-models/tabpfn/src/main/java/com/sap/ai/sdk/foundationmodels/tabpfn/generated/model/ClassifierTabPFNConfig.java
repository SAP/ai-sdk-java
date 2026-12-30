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
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** ClassifierTabPFNConfig */
// CHECKSTYLE:OFF
public class ClassifierTabPFNConfig
// CHECKSTYLE:ON
{
  @JsonProperty("n_estimators")
  private Integer nEstimators;

  @JsonProperty("categorical_features_indices")
  private List<Integer> categoricalFeaturesIndices;

  @JsonProperty("softmax_temperature")
  private BigDecimal softmaxTemperature;

  @JsonProperty("average_before_softmax")
  private ClassifierTabPFNConfigAverageBeforeSoftmax averageBeforeSoftmax;

  @JsonProperty("random_state")
  private Integer randomState;

  @JsonProperty("inference_config")
  private Map<String, Object> inferenceConfig;

  /**
   * &#x60;autocast&#x60; always uses mixed precision. &#x60;auto&#x60; selects the precision from
   * the hardware.
   */
  public enum InferencePrecisionEnum {
    /** The AUTOCAST option of this ClassifierTabPFNConfig */
    AUTOCAST("autocast"),

    /** The AUTO option of this ClassifierTabPFNConfig */
    AUTO("auto"),

    /** The UNKNOWN_DEFAULT_OPEN_API option of this ClassifierTabPFNConfig */
    UNKNOWN_DEFAULT_OPEN_API("unknown_default_open_api");

    private String value;

    InferencePrecisionEnum(String value) {
      this.value = value;
    }

    /**
     * Get the value of the enum
     *
     * @return The enum value
     */
    @JsonValue
    @Nonnull
    public String getValue() {
      return value;
    }

    /**
     * Get the String value of the enum value.
     *
     * @return The enum value as String
     */
    @Override
    @Nonnull
    public String toString() {
      return String.valueOf(value);
    }

    /**
     * Get the enum value from a String value
     *
     * @param value The String value
     * @return The enum value of type ClassifierTabPFNConfig
     */
    @JsonCreator
    @Nullable
    public static InferencePrecisionEnum fromValue(@Nonnull final String value) {
      for (InferencePrecisionEnum b : InferencePrecisionEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      return null;
    }
  }

  @JsonProperty("inference_precision")
  private InferencePrecisionEnum inferencePrecision;

  @JsonProperty("presets")
  private ClassifierTabPFNConfigPresets presets;

  @JsonProperty("n_preprocessing_jobs")
  private Integer nPreprocessingJobs = 4;

  @JsonProperty("fit_mode")
  private FitMode fitMode;

  @JsonProperty("memory_saving_mode")
  private Boolean memorySavingMode;

  @JsonProperty("balance_probabilities")
  private Boolean balanceProbabilities;

  @JsonAnySetter @JsonAnyGetter
  private final Map<String, Object> cloudSdkCustomFields = new LinkedHashMap<>();

  /** Default constructor for ClassifierTabPFNConfig. */
  protected ClassifierTabPFNConfig() {}

  /**
   * Set the nEstimators of this {@link ClassifierTabPFNConfig} instance and return the same
   * instance.
   *
   * @param nEstimators Ensemble size. The model averages this number of forward passes, and each
   *     pass uses a different preprocessed view of the data. If unset, TabPFN selects the size. It
   *     selects 8 for most data. For wide tables, it selects more, so that each column gets to at
   *     least one ensemble member. Minimum: 1 Maximum: 8
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig nEstimators(@Nullable final Integer nEstimators) {
    this.nEstimators = nEstimators;
    return this;
  }

  /**
   * Ensemble size. The model averages this number of forward passes, and each pass uses a different
   * preprocessed view of the data. If unset, TabPFN selects the size. It selects 8 for most data.
   * For wide tables, it selects more, so that each column gets to at least one ensemble member.
   * minimum: 1 maximum: 8
   *
   * @return nEstimators The nEstimators of this {@link ClassifierTabPFNConfig} instance.
   */
  @Nullable
  public Integer getnEstimators() {
    return nEstimators;
  }

  /**
   * Set the nEstimators of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param nEstimators Ensemble size. The model averages this number of forward passes, and each
   *     pass uses a different preprocessed view of the data. If unset, TabPFN selects the size. It
   *     selects 8 for most data. For wide tables, it selects more, so that each column gets to at
   *     least one ensemble member. Minimum: 1 Maximum: 8
   */
  public void setnEstimators(@Nullable final Integer nEstimators) {
    this.nEstimators = nEstimators;
  }

  /**
   * Set the categoricalFeaturesIndices of this {@link ClassifierTabPFNConfig} instance and return
   * the same instance.
   *
   * @param categoricalFeaturesIndices 0-based indices of the categorical columns. If unset, the
   *     model finds the categorical columns.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig categoricalFeaturesIndices(
      @Nullable final List<Integer> categoricalFeaturesIndices) {
    this.categoricalFeaturesIndices = categoricalFeaturesIndices;
    return this;
  }

  /**
   * Add one categoricalFeaturesIndices instance to this {@link ClassifierTabPFNConfig}.
   *
   * @param categoricalFeaturesIndicesItem The categoricalFeaturesIndices that should be added
   * @return The same instance of type {@link ClassifierTabPFNConfig}
   */
  @Nonnull
  public ClassifierTabPFNConfig addCategoricalFeaturesIndicesItem(
      @Nonnull final Integer categoricalFeaturesIndicesItem) {
    if (this.categoricalFeaturesIndices == null) {
      this.categoricalFeaturesIndices = new ArrayList<>();
    }
    this.categoricalFeaturesIndices.add(categoricalFeaturesIndicesItem);
    return this;
  }

  /**
   * 0-based indices of the categorical columns. If unset, the model finds the categorical columns.
   *
   * @return categoricalFeaturesIndices The categoricalFeaturesIndices of this {@link
   *     ClassifierTabPFNConfig} instance.
   */
  @Nullable
  public List<Integer> getCategoricalFeaturesIndices() {
    return categoricalFeaturesIndices;
  }

  /**
   * Set the categoricalFeaturesIndices of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param categoricalFeaturesIndices 0-based indices of the categorical columns. If unset, the
   *     model finds the categorical columns.
   */
  public void setCategoricalFeaturesIndices(
      @Nullable final List<Integer> categoricalFeaturesIndices) {
    this.categoricalFeaturesIndices = categoricalFeaturesIndices;
  }

  /**
   * Set the softmaxTemperature of this {@link ClassifierTabPFNConfig} instance and return the same
   * instance.
   *
   * @param softmaxTemperature A lower value makes the predicted probabilities more confident. The
   *     value 1.0 has no effect. If unset, the model uses its default value.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig softmaxTemperature(@Nullable final BigDecimal softmaxTemperature) {
    this.softmaxTemperature = softmaxTemperature;
    return this;
  }

  /**
   * A lower value makes the predicted probabilities more confident. The value 1.0 has no effect. If
   * unset, the model uses its default value.
   *
   * @return softmaxTemperature The softmaxTemperature of this {@link ClassifierTabPFNConfig}
   *     instance.
   */
  @Nullable
  public BigDecimal getSoftmaxTemperature() {
    return softmaxTemperature;
  }

  /**
   * Set the softmaxTemperature of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param softmaxTemperature A lower value makes the predicted probabilities more confident. The
   *     value 1.0 has no effect. If unset, the model uses its default value.
   */
  public void setSoftmaxTemperature(@Nullable final BigDecimal softmaxTemperature) {
    this.softmaxTemperature = softmaxTemperature;
  }

  /**
   * Set the averageBeforeSoftmax of this {@link ClassifierTabPFNConfig} instance and return the
   * same instance.
   *
   * @param averageBeforeSoftmax The averageBeforeSoftmax of this {@link ClassifierTabPFNConfig}
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig averageBeforeSoftmax(
      @Nullable final ClassifierTabPFNConfigAverageBeforeSoftmax averageBeforeSoftmax) {
    this.averageBeforeSoftmax = averageBeforeSoftmax;
    return this;
  }

  /**
   * Get averageBeforeSoftmax
   *
   * @return averageBeforeSoftmax The averageBeforeSoftmax of this {@link ClassifierTabPFNConfig}
   *     instance.
   */
  @Nullable
  public ClassifierTabPFNConfigAverageBeforeSoftmax getAverageBeforeSoftmax() {
    return averageBeforeSoftmax;
  }

  /**
   * Set the averageBeforeSoftmax of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param averageBeforeSoftmax The averageBeforeSoftmax of this {@link ClassifierTabPFNConfig}
   */
  public void setAverageBeforeSoftmax(
      @Nullable final ClassifierTabPFNConfigAverageBeforeSoftmax averageBeforeSoftmax) {
    this.averageBeforeSoftmax = averageBeforeSoftmax;
  }

  /**
   * Set the randomState of this {@link ClassifierTabPFNConfig} instance and return the same
   * instance.
   *
   * @param randomState Random seed. The same seed gives the same results. If unset, TabPFN uses its
   *     default seed.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig randomState(@Nullable final Integer randomState) {
    this.randomState = randomState;
    return this;
  }

  /**
   * Random seed. The same seed gives the same results. If unset, TabPFN uses its default seed.
   *
   * @return randomState The randomState of this {@link ClassifierTabPFNConfig} instance.
   */
  @Nullable
  public Integer getRandomState() {
    return randomState;
  }

  /**
   * Set the randomState of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param randomState Random seed. The same seed gives the same results. If unset, TabPFN uses its
   *     default seed.
   */
  public void setRandomState(@Nullable final Integer randomState) {
    this.randomState = randomState;
  }

  /**
   * Set the inferenceConfig of this {@link ClassifierTabPFNConfig} instance and return the same
   * instance.
   *
   * @param inferenceConfig Advanced inference settings. See
   *     &#x60;tabpfn.inference_config.InferenceConfig&#x60; in the TabPFN package.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig inferenceConfig(
      @Nullable final Map<String, Object> inferenceConfig) {
    this.inferenceConfig = inferenceConfig;
    return this;
  }

  /**
   * Put one inferenceConfig instance to this {@link ClassifierTabPFNConfig} instance.
   *
   * @param key The String key of this inferenceConfig instance
   * @param inferenceConfigItem The inferenceConfig that should be added under the given key
   * @return The same instance of type {@link ClassifierTabPFNConfig}
   */
  @Nonnull
  public ClassifierTabPFNConfig putinferenceConfigItem(
      @Nonnull final String key, @Nullable final Object inferenceConfigItem) {
    if (this.inferenceConfig == null) {
      this.inferenceConfig = new HashMap<>();
    }
    this.inferenceConfig.put(key, inferenceConfigItem);
    return this;
  }

  /**
   * Advanced inference settings. See &#x60;tabpfn.inference_config.InferenceConfig&#x60; in the
   * TabPFN package.
   *
   * @return inferenceConfig The inferenceConfig of this {@link ClassifierTabPFNConfig} instance.
   */
  @Nullable
  public Map<String, Object> getInferenceConfig() {
    return inferenceConfig;
  }

  /**
   * Set the inferenceConfig of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param inferenceConfig Advanced inference settings. See
   *     &#x60;tabpfn.inference_config.InferenceConfig&#x60; in the TabPFN package.
   */
  public void setInferenceConfig(@Nullable final Map<String, Object> inferenceConfig) {
    this.inferenceConfig = inferenceConfig;
  }

  /**
   * Set the inferencePrecision of this {@link ClassifierTabPFNConfig} instance and return the same
   * instance.
   *
   * @param inferencePrecision &#x60;autocast&#x60; always uses mixed precision. &#x60;auto&#x60;
   *     selects the precision from the hardware.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig inferencePrecision(
      @Nullable final InferencePrecisionEnum inferencePrecision) {
    this.inferencePrecision = inferencePrecision;
    return this;
  }

  /**
   * &#x60;autocast&#x60; always uses mixed precision. &#x60;auto&#x60; selects the precision from
   * the hardware.
   *
   * @return inferencePrecision The inferencePrecision of this {@link ClassifierTabPFNConfig}
   *     instance.
   */
  @Nullable
  public InferencePrecisionEnum getInferencePrecision() {
    return inferencePrecision;
  }

  /**
   * Set the inferencePrecision of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param inferencePrecision &#x60;autocast&#x60; always uses mixed precision. &#x60;auto&#x60;
   *     selects the precision from the hardware.
   */
  public void setInferencePrecision(@Nullable final InferencePrecisionEnum inferencePrecision) {
    this.inferencePrecision = inferencePrecision;
  }

  /**
   * Set the presets of this {@link ClassifierTabPFNConfig} instance and return the same instance.
   *
   * @param presets The presets of this {@link ClassifierTabPFNConfig}
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig presets(@Nullable final ClassifierTabPFNConfigPresets presets) {
    this.presets = presets;
    return this;
  }

  /**
   * Get presets
   *
   * @return presets The presets of this {@link ClassifierTabPFNConfig} instance.
   */
  @Nullable
  public ClassifierTabPFNConfigPresets getPresets() {
    return presets;
  }

  /**
   * Set the presets of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param presets The presets of this {@link ClassifierTabPFNConfig}
   */
  public void setPresets(@Nullable final ClassifierTabPFNConfigPresets presets) {
    this.presets = presets;
  }

  /**
   * Set the nPreprocessingJobs of this {@link ClassifierTabPFNConfig} instance and return the same
   * instance.
   *
   * @param nPreprocessingJobs Number of worker processes for preprocessing.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig nPreprocessingJobs(@Nullable final Integer nPreprocessingJobs) {
    this.nPreprocessingJobs = nPreprocessingJobs;
    return this;
  }

  /**
   * Number of worker processes for preprocessing.
   *
   * @return nPreprocessingJobs The nPreprocessingJobs of this {@link ClassifierTabPFNConfig}
   *     instance.
   */
  @Nonnull
  public Integer getnPreprocessingJobs() {
    return nPreprocessingJobs;
  }

  /**
   * Set the nPreprocessingJobs of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param nPreprocessingJobs Number of worker processes for preprocessing.
   */
  public void setnPreprocessingJobs(@Nullable final Integer nPreprocessingJobs) {
    this.nPreprocessingJobs = nPreprocessingJobs;
  }

  /**
   * Set the fitMode of this {@link ClassifierTabPFNConfig} instance and return the same instance.
   *
   * @param fitMode How the model prepares the fit.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig fitMode(@Nullable final FitMode fitMode) {
    this.fitMode = fitMode;
    return this;
  }

  /**
   * How the model prepares the fit.
   *
   * @return fitMode The fitMode of this {@link ClassifierTabPFNConfig} instance.
   */
  @Nonnull
  public FitMode getFitMode() {
    return fitMode;
  }

  /**
   * Set the fitMode of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param fitMode How the model prepares the fit.
   */
  public void setFitMode(@Nullable final FitMode fitMode) {
    this.fitMode = fitMode;
  }

  /**
   * Set the memorySavingMode of this {@link ClassifierTabPFNConfig} instance and return the same
   * instance.
   *
   * @param memorySavingMode If true, the model divides parts of the computation into batches to use
   *     less memory. If unset, the model decides.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig memorySavingMode(@Nullable final Boolean memorySavingMode) {
    this.memorySavingMode = memorySavingMode;
    return this;
  }

  /**
   * If true, the model divides parts of the computation into batches to use less memory. If unset,
   * the model decides.
   *
   * @return memorySavingMode The memorySavingMode of this {@link ClassifierTabPFNConfig} instance.
   */
  @Nullable
  public Boolean isMemorySavingMode() {
    return memorySavingMode;
  }

  /**
   * Set the memorySavingMode of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param memorySavingMode If true, the model divides parts of the computation into batches to use
   *     less memory. If unset, the model decides.
   */
  public void setMemorySavingMode(@Nullable final Boolean memorySavingMode) {
    this.memorySavingMode = memorySavingMode;
  }

  /**
   * Set the balanceProbabilities of this {@link ClassifierTabPFNConfig} instance and return the
   * same instance.
   *
   * @param balanceProbabilities If true, the model adjusts the probabilities for the class
   *     distribution of the training data. This can help with imbalanced classes when the metric
   *     ignores class imbalance, such as balanced accuracy.
   * @return The same instance of this {@link ClassifierTabPFNConfig} class
   */
  @Nonnull
  public ClassifierTabPFNConfig balanceProbabilities(@Nullable final Boolean balanceProbabilities) {
    this.balanceProbabilities = balanceProbabilities;
    return this;
  }

  /**
   * If true, the model adjusts the probabilities for the class distribution of the training data.
   * This can help with imbalanced classes when the metric ignores class imbalance, such as balanced
   * accuracy.
   *
   * @return balanceProbabilities The balanceProbabilities of this {@link ClassifierTabPFNConfig}
   *     instance.
   */
  @Nullable
  public Boolean isBalanceProbabilities() {
    return balanceProbabilities;
  }

  /**
   * Set the balanceProbabilities of this {@link ClassifierTabPFNConfig} instance.
   *
   * @param balanceProbabilities If true, the model adjusts the probabilities for the class
   *     distribution of the training data. This can help with imbalanced classes when the metric
   *     ignores class imbalance, such as balanced accuracy.
   */
  public void setBalanceProbabilities(@Nullable final Boolean balanceProbabilities) {
    this.balanceProbabilities = balanceProbabilities;
  }

  /**
   * Get the names of the unrecognizable properties of the {@link ClassifierTabPFNConfig}.
   *
   * @return The set of properties names
   */
  @JsonIgnore
  @Nonnull
  public Set<String> getCustomFieldNames() {
    return cloudSdkCustomFields.keySet();
  }

  /**
   * Get the value of an unrecognizable property of this {@link ClassifierTabPFNConfig} instance.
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
      throw new NoSuchElementException(
          "ClassifierTabPFNConfig has no field with name '" + name + "'.");
    }
    return cloudSdkCustomFields.get(name);
  }

  /**
   * Get the value of all properties of this {@link ClassifierTabPFNConfig} instance including
   * unrecognized properties.
   *
   * @return The map of all properties
   */
  @JsonIgnore
  @Nonnull
  public Map<String, Object> toMap() {
    final Map<String, Object> declaredFields = new LinkedHashMap<>(cloudSdkCustomFields);
    if (nEstimators != null) declaredFields.put("nEstimators", nEstimators);
    if (categoricalFeaturesIndices != null)
      declaredFields.put("categoricalFeaturesIndices", categoricalFeaturesIndices);
    if (softmaxTemperature != null) declaredFields.put("softmaxTemperature", softmaxTemperature);
    if (averageBeforeSoftmax != null)
      declaredFields.put("averageBeforeSoftmax", averageBeforeSoftmax);
    if (randomState != null) declaredFields.put("randomState", randomState);
    if (inferenceConfig != null) declaredFields.put("inferenceConfig", inferenceConfig);
    if (inferencePrecision != null) declaredFields.put("inferencePrecision", inferencePrecision);
    if (presets != null) declaredFields.put("presets", presets);
    if (nPreprocessingJobs != null) declaredFields.put("nPreprocessingJobs", nPreprocessingJobs);
    if (fitMode != null) declaredFields.put("fitMode", fitMode);
    if (memorySavingMode != null) declaredFields.put("memorySavingMode", memorySavingMode);
    if (balanceProbabilities != null)
      declaredFields.put("balanceProbabilities", balanceProbabilities);
    return declaredFields;
  }

  /**
   * Set an unrecognizable property of this {@link ClassifierTabPFNConfig} instance. If the map
   * previously contained a mapping for the key, the old value is replaced by the specified value.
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
    final ClassifierTabPFNConfig classifierTabPFNConfig = (ClassifierTabPFNConfig) o;
    return Objects.equals(this.cloudSdkCustomFields, classifierTabPFNConfig.cloudSdkCustomFields)
        && Objects.equals(this.nEstimators, classifierTabPFNConfig.nEstimators)
        && Objects.equals(
            this.categoricalFeaturesIndices, classifierTabPFNConfig.categoricalFeaturesIndices)
        && Objects.equals(this.softmaxTemperature, classifierTabPFNConfig.softmaxTemperature)
        && Objects.equals(this.averageBeforeSoftmax, classifierTabPFNConfig.averageBeforeSoftmax)
        && Objects.equals(this.randomState, classifierTabPFNConfig.randomState)
        && Objects.equals(this.inferenceConfig, classifierTabPFNConfig.inferenceConfig)
        && Objects.equals(this.inferencePrecision, classifierTabPFNConfig.inferencePrecision)
        && Objects.equals(this.presets, classifierTabPFNConfig.presets)
        && Objects.equals(this.nPreprocessingJobs, classifierTabPFNConfig.nPreprocessingJobs)
        && Objects.equals(this.fitMode, classifierTabPFNConfig.fitMode)
        && Objects.equals(this.memorySavingMode, classifierTabPFNConfig.memorySavingMode)
        && Objects.equals(this.balanceProbabilities, classifierTabPFNConfig.balanceProbabilities);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        nEstimators,
        categoricalFeaturesIndices,
        softmaxTemperature,
        averageBeforeSoftmax,
        randomState,
        inferenceConfig,
        inferencePrecision,
        presets,
        nPreprocessingJobs,
        fitMode,
        memorySavingMode,
        balanceProbabilities,
        cloudSdkCustomFields);
  }

  @Override
  @Nonnull
  public String toString() {
    final StringBuilder sb = new StringBuilder();
    sb.append("class ClassifierTabPFNConfig {\n");
    sb.append("    nEstimators: ").append(toIndentedString(nEstimators)).append("\n");
    sb.append("    categoricalFeaturesIndices: ")
        .append(toIndentedString(categoricalFeaturesIndices))
        .append("\n");
    sb.append("    softmaxTemperature: ").append(toIndentedString(softmaxTemperature)).append("\n");
    sb.append("    averageBeforeSoftmax: ")
        .append(toIndentedString(averageBeforeSoftmax))
        .append("\n");
    sb.append("    randomState: ").append(toIndentedString(randomState)).append("\n");
    sb.append("    inferenceConfig: ").append(toIndentedString(inferenceConfig)).append("\n");
    sb.append("    inferencePrecision: ").append(toIndentedString(inferencePrecision)).append("\n");
    sb.append("    presets: ").append(toIndentedString(presets)).append("\n");
    sb.append("    nPreprocessingJobs: ").append(toIndentedString(nPreprocessingJobs)).append("\n");
    sb.append("    fitMode: ").append(toIndentedString(fitMode)).append("\n");
    sb.append("    memorySavingMode: ").append(toIndentedString(memorySavingMode)).append("\n");
    sb.append("    balanceProbabilities: ")
        .append(toIndentedString(balanceProbabilities))
        .append("\n");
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

  /** Create a new {@link ClassifierTabPFNConfig} instance. No arguments are required. */
  public static ClassifierTabPFNConfig create() {
    return new ClassifierTabPFNConfig();
  }
}
