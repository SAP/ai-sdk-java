# Handling Breaking Changes in Dependencies

Status: In Progress

## Context

We try to provide stable API through our SDK as much as possible.
We also directly depend on several other SDKs (model providers `OpenAI` and `Anthropic` in `foundation-models` as well as `SpringAI`).
For these SDKs, we often expose client classes directly to our users.
This was a deliberate decision in order to keep maintenance effort reasonable.
Nevertheless, this leads us to the current dilemma of having to decide how to handle breaking changes in these upstream SDKs we depend on. 

### Factors

The factors that should be considered during decision-making for this topic include the following.
- **Stability:** Our SDK aims to be a stable tool to enable easy usage of AI Core functionalities in Java code. Having breaking changes often undermines this goal. 
- **New Features:** Our SDK aims to enable and be compatible with the newest features of client SDKs. Not supporting this decreases the usability of the SDK in the long term.  
- **Flexibility:** If our SDK supports multiple different versions of features its value for users might increase. 
- **Maintainability:** We need to be able to maintain our SDK in the short and long term.
- **Reliability:** A reasonable release strategy when it comes to breaking changes and major releases makes it easier for users to use our SDK. (See *Stability* above.)

### Options

Below is a list of different approaches we could follow.
A decision is proposed in the subsequent section.

#### 1. Forward changes directly 

As soon as a new major version with breaking changes of an upstream SDK is published, we merge them into our code and support it in the next minor release.

Pros:
- Users get new feature quickly.
- Maintenance is relatively low, we only need to implement these changes once. 

Cons:
- We would forward breaking changes directly to our users in a minor version.
- Our users have to update to new versions of those upstream SDKs if they want new features from our SDK. 

#### 2. Give a grace period for users, then forward changes

As soon as a new major version with breaking changes of an upstream SDK is published, we mark the relevant code in our SDK as `deprecated`.
Additionally, we communicate a date at which the new version will be used (including breaking changes in a future minor version).

Pros:
- Users know when to expect new features but have time to prepare the change.
- Maintenance is relatively low. We only need to implement these changes once, but we need to keep our set timeline.

Cons:
- At some point we will forward breaking changes in a minor version.
- Once the grace period ends, our users have to update to new versions of upstream SDKs if they want new features from our SDK. The can also not change earlier.

#### 3. Have new and ald version next to each other in duplicate modules

When a new major version with breaking changes of an upstream SDK is published, we duplicate the respective module of our code so we have one module supporting the new version and one module supporting the old.
We mark the module supporting the old version as `deprecated` with a clear date for removal (might be next major version).

Pros:
- Users can use new features immediately.
- Users can switch from one version to the next on their own time.

Cons:
- Significantly higher maintenance effort for us due to multiple modules next to each other. 

#### 4. Collect breaking changes until next major version

This basically results in a pretty similar state as Option 2 above.
The upside here would be that we only have breaking changes in major versions.
The question could then be how often we do major version.
Having major version releases more often decreases stability but enables users to use newer features quicker.

## Decision

The current proposal is to go with a mix of Options 3 and 4.
For modules in `foundation-modules`, it might not be too much effort to handle duplicated modules (Option 3).
For dependencies like Spring and Spring AI, which are used over multiple of our modules, this approach would not be feasible.
In those cases we would wait for the next major version (at most once a year), similar as we did it for Spring Ai v2 (Option 4).

## Consequences

Users can rely on our API not breaking while still be able to use the newest AI Core feature together with any reasonable version of client SDKs.
For some changes, they have to wait some time until a new major release of our SDK.

From our perspective, we have a slightly higher maintenance effort than currently.