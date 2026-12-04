# CHUPA — Milestone 3
# Revised Project Complexity and Technical Scope

**Project:** Campus Hub for Uncrowded Places & Availability  
**Team:** CPEN 221 — Group 24  
**Project Manager:** Angad Sidhu

---

# 1. Introduction

Following the feedback received on Milestone 1, our team has decided to significantly expand the technical scope of CHUPA.

Our original concept focused primarily on providing students with a centralized platform for discovering study spaces around UBC. However, a basic directory containing study space information, search functionality, and static ratings does not introduce sufficient technical complexity for the expectations of this project.

We therefore intend to develop CHUPA into a more sophisticated study-space discovery, occupancy estimation, and recommendation system.

Rather than simply displaying information, CHUPA will actively process user preferences, analyze community-submitted occupancy reports, calculate recommendation scores, and manage information submitted by multiple users.

The revised application will incorporate several important software engineering concepts, including:

- Algorithm design and computational complexity.
- Data structures and abstract data types.
- Time-dependent data processing.
- Geographical distance calculations.
- Concurrent data access and synchronization.
- Persistent data management.
- Client-server architecture.
- Data validation and error handling.

The following sections describe the additional functionality we intend to implement and the technical approaches we will use to solve the associated engineering challenges.

---

# 2. Advanced Study Space Recommendation Engine

## 2.1 Overview

One of the primary features we intend to introduce is an algorithmic recommendation engine.

Rather than simply allowing students to browse a list of study spaces, CHUPA will evaluate available locations and rank them according to individual preferences.

For example, a student might prioritize:

- A quiet environment.
- Availability of electrical outlets.
- Low occupancy.
- Short walking distance.
- Access to specific amenities.

Instead of requiring the student to manually examine every location, CHUPA will calculate how suitable each study space is and present the highest-ranked results.

## 2.2 Technical Approach

We intend to implement a multi-criteria scoring algorithm.

Each study space will contain structured information describing its characteristics, including amenities, noise level, occupancy estimate, and geographical coordinates.

The recommendation engine will receive the user's preferences and evaluate each eligible study space.

Our algorithm will follow these steps:

1. Retrieve the available study spaces from the data management component.
2. Identify mandatory user requirements, such as requiring electrical outlets.
3. Eliminate locations that do not satisfy mandatory requirements.
4. Evaluate the remaining locations against the user's preferences.
5. Calculate a recommendation score for each location.
6. Sort the locations according to their scores.
7. Return the highest-ranked results.

## 2.3 Scoring Algorithm

We intend to implement a weighted scoring system.

Each study space will receive a score based on several criteria:

| Criterion | Example Weight |
|---|---:|
| Quietness | 30% |
| Occupancy | 30% |
| Walking Distance | 20% |
| Amenities | 20% |
| **Total** | **100%** |

Each criterion will receive a normalized score between 0 and 100.

The overall recommendation score will be calculated using:

\[
S = 0.30Q + 0.30O + 0.20D + 0.20A
\]

Where:

- \(Q\) represents the quietness score.
- \(O\) represents the occupancy suitability score.
- \(D\) represents the distance suitability score.
- \(A\) represents the amenities matching score.

The weights will be adjustable according to user preferences.

For example, a student prioritizing quietness could assign a greater weight to quietness while reducing the importance of distance.

Mandatory requirements will be handled separately from weighted preferences so that a location missing a required amenity cannot receive a high recommendation score simply because it performs well in other categories.

## 2.4 Implementation Challenges

The main challenge will be designing a scoring system that handles different types of information consistently.

For example, quietness may be represented using a categorical scale, while walking distance is represented numerically.

We will address this by converting the different criteria into normalized scores before combining them.

We will also need to handle missing or outdated information so that incomplete data does not produce misleading recommendations.

**Technical Concepts:**

- Sorting algorithms.
- Weighted scoring algorithms.
- Data normalization.
- Filtering and searching.
- Computational complexity.
- Custom comparison logic.

---

# 3. Community-Based Occupancy Estimation System

## 3.1 Overview

We intend to introduce a community-based occupancy reporting system that allows students to contribute information about how crowded individual study spaces currently are.

This feature will distinguish CHUPA from a conventional study-space directory.

Students will be able to submit occupancy reports indicating whether a location is:

- Low occupancy.
- Moderate occupancy.
- High occupancy.

Each submission will be associated with a study space and a timestamp.

CHUPA will process these submissions to estimate the current occupancy level of each location.

Importantly, these estimates will be based on community-submitted information rather than claiming to have direct access to UBC's internal occupancy systems.

## 3.2 Technical Approach

The backend will maintain a collection of occupancy reports associated with individual study spaces.

Each report will contain information such as:

| Field | Data Type | Description |
|---|---|---|
| Report ID | Integer or String | Unique report identifier. |
| Study Space ID | Integer or String | Identifies the associated location. |
| Occupancy Level | Integer | Represents low, moderate, or high occupancy. |
| Timestamp | Date/Time | Records when the report was submitted. |

We intend to implement an occupancy estimation algorithm that considers both the reported occupancy levels and the age of each submission.

## 3.3 Time-Weighted Occupancy Algorithm

A significant limitation of ordinary occupancy reporting is that older information becomes less reliable.

For example, a report indicating that a library was nearly empty two hours ago may no longer be useful.

To address this, we intend to implement a time-weighted estimation algorithm.

Each report will receive a weight based on its age.

One possible weighting function is:

\[
w_i = e^{-\lambda t_i}
\]

Where:

- \(w_i\) represents the report's weight.
- \(t_i\) represents the age of the report in minutes.
- \(\lambda\) controls how quickly older reports lose influence.

The estimated occupancy will then be calculated using:

\[
O = \frac{\sum_{i=1}^{n}w_i o_i}
{\sum_{i=1}^{n}w_i}
\]

Where:

- \(o_i\) represents the numerical occupancy value of a report.
- \(w_i\) represents its time-dependent weight.
- \(n\) represents the number of eligible reports.

For example, we could represent low, moderate, and high occupancy using values of 1, 2, and 3 respectively.

The resulting estimate would be converted back into an understandable occupancy category.

We will also establish a maximum report age so that sufficiently outdated reports are excluded entirely.

If no sufficiently recent reports exist, the application will indicate that occupancy information is unavailable rather than presenting an unreliable estimate.

## 3.4 Implementation Challenges

The primary challenge is ensuring that occupancy estimates remain meaningful as new reports are submitted and existing reports become outdated.

We will address this by:

1. Storing timestamps with every submission.
2. Calculating report age during estimation.
3. Applying time-dependent weights.
4. Excluding reports outside the freshness window.
5. Recalculating estimates when new reports arrive.

We will also implement input validation to prevent invalid occupancy values from entering the dataset.

**Technical Concepts:**

- Time-dependent algorithms.
- Weighted averages.
- Timestamp processing.
- Data aggregation.
- Numerical computation.
- Input validation.

---

# 4. Geographical Distance and Location-Based Search

## 4.1 Overview

We intend to expand CHUPA's geographical functionality beyond simply displaying study spaces on a map.

The application will use geographical coordinates to calculate distances between the user's selected starting location and available study spaces.

This will allow students to find suitable study spaces based on both their preferences and their geographical proximity.

For example, a student located near the Nest could request recommendations for quiet study spaces within a specified walking-distance radius.

## 4.2 Technical Approach

Each study space will contain geographical coordinates:

- Latitude.
- Longitude.

The application will use a geographical distance calculation to determine how far each location is from the user's selected starting point.

We intend to use the Haversine formula:

\[
a =
\sin^2\left(\frac{\Delta\phi}{2}\right)
+
\cos(\phi_1)\cos(\phi_2)
\sin^2\left(\frac{\Delta\lambda}{2}\right)
\]

\[
d = 2R\arcsin(\sqrt{a})
\]

Where:

- \(\phi_1,\phi_2\) represent the latitudes.
- \(\lambda_1,\lambda_2\) represent the longitudes.
- \(R\) represents the Earth's approximate radius.
- \(d\) represents the calculated distance.

This will allow us to calculate approximate geographical distances between locations.

The resulting distance can then be incorporated into the recommendation engine.

We also intend to integrate a mapping library such as Leaflet to display study spaces and their geographical locations through an interactive interface.

Where feasible, we will investigate integrating walking directions through a routing service rather than treating straight-line distance as actual walking distance.

## 4.3 Implementation Challenges

The main challenge is processing geographical coordinates accurately and efficiently.

We will implement the distance calculation as a reusable function so that it can be tested independently and used by the recommendation engine.

We will also ensure that missing or invalid coordinates are handled appropriately.

**Technical Concepts:**

- Mathematical algorithms.
- Geographical coordinate systems.
- Trigonometric calculations.
- Sorting and filtering.
- External library integration.

---

# 5. Concurrent Data Management

## 5.1 Overview

CHUPA is intended to support multiple students interacting with the application.

This introduces an important engineering challenge: multiple users may attempt to access or modify shared information simultaneously.

For example:

- Two students may submit occupancy reports for the same study space.
- Multiple students may submit reviews at approximately the same time.
- One request may retrieve information while another request modifies it.

Without appropriate synchronization, simultaneous operations could produce inconsistent data or cause updates to be lost.

We therefore intend to introduce concurrency management into the backend.

## 5.2 Technical Approach

We intend to implement thread-safe data management for shared application information.

The backend will use appropriate synchronization mechanisms when accessing or modifying shared collections.

For example, when a student submits an occupancy report:

1. The backend receives and validates the submission.
2. The backend obtains the appropriate synchronization mechanism.
3. The report is added to the shared occupancy dataset.
4. The updated information is made available to other requests.
5. The synchronization mechanism is released.

We will investigate Java synchronization mechanisms such as:

- `synchronized` methods and blocks.
- Locks and mutual exclusion.
- Thread-safe collections where appropriate.

We will choose the appropriate approach based on how the backend is implemented.

## 5.3 Implementation Challenges

The main challenge will be preventing concurrent requests from interfering with one another.

For example, two threads should not simultaneously modify a shared collection in a way that causes one submission to overwrite or remove the other.

We will identify shared mutable data and protect operations that require atomic execution.

We will also write tests that simulate multiple simultaneous submissions to verify that all valid updates are retained.

**Technical Concepts:**

- Multithreading.
- Synchronization.
- Mutual exclusion.
- Thread safety.
- Shared mutable state.
- Concurrent data structures.

---

# 6. Persistent Data Management and Data Architecture

## 6.1 Overview

We intend to develop a more structured data management system rather than relying on hardcoded information throughout the application.

CHUPA will maintain several interconnected types of information, including:

- Study spaces.
- Amenities.
- Occupancy reports.
- Reviews and ratings.
- Geographical coordinates.

The data management component will be responsible for organizing this information and providing controlled access to the other components.

## 6.2 Proposed Data Structures

We intend to introduce dedicated data representations for the application's primary entities.

| Data Structure | Responsibilities |
|---|---|
| `StudySpace` | Stores location details, coordinates, amenities, and other study-space information. |
| `OccupancyReport` | Stores occupancy submissions and associated timestamps. |
| `Review` | Stores ratings and written feedback. |
| `Recommendation` | Stores or represents calculated recommendation results. |

We will also investigate appropriate collections for managing these objects.

For example:

- A `HashMap` can associate study space identifiers with their corresponding objects.
- An `ArrayList` can store collections of reviews and occupancy reports.
- A `HashSet` can help manage unique identifiers or amenity categories.
- Sorting collections can organize study spaces according to recommendation scores.

The final selection will depend on the operations that each component needs to perform.

## 6.3 Persistent Storage

The application will need to retain information even when the backend is restarted.

We therefore intend to implement persistent data storage.

Our initial approach will be to investigate structured JSON files for storing study spaces, occupancy reports, and reviews.

The data management component will be responsible for:

1. Loading existing data when the application starts.
2. Converting stored information into the appropriate Java objects.
3. Providing controlled access to the information.
4. Processing updates and submissions.
5. Saving modified information to persistent storage.

We will ensure that incomplete or invalid data files are handled without causing the entire application to fail.

## 6.4 Implementation Challenges

The main challenge will be maintaining consistency between the application's in-memory objects and its persistent storage.

We will establish clear responsibilities for loading, modifying, and saving data.

We will also investigate safe file-writing strategies so that an interrupted write does not leave the application with corrupted data.

**Technical Concepts:**

- Abstract Data Types.
- Object-oriented design.
- Hash maps and collections.
- Data serialization.
- File I/O.
- Data validation.
- Persistent storage.

---

# 7. Client-Server Architecture and Component Integration

## 7.1 Overview

We intend to develop CHUPA using a client-server architecture.

The frontend will be responsible for presenting information and receiving user input, while the backend will manage data, execute algorithms, and process requests.

This separation will allow different team members to develop their assigned components independently while maintaining clearly defined communication interfaces.

## 7.2 Proposed Architecture

The application will consist of the following major components:

### Frontend — User Interface

Responsible for:

- Displaying study spaces.
- Presenting the interactive map.
- Collecting user preferences.
- Displaying recommendations.
- Allowing occupancy reports and reviews to be submitted.

### Backend — Application Server

Responsible for:

- Receiving frontend requests.
- Validating submitted information.
- Retrieving and updating data.
- Executing recommendation algorithms.
- Calculating occupancy estimates.
- Returning appropriate responses.

### Data Management Component

Responsible for:

- Maintaining study space information.
- Managing reviews and occupancy reports.
- Loading and saving persistent information.
- Providing controlled access to shared data.

### Processing Component

Responsible for:

- Calculating recommendation scores.
- Estimating occupancy.
- Calculating geographical distances.
- Filtering and ranking study spaces.

## 7.3 Communication Between Components

We intend to establish defined interfaces between the frontend and backend.

The backend will expose endpoints for operations such as:

| Endpoint | Purpose |
|---|---|
| `GET /spots` | Retrieve available study spaces. |
| `GET /spots/{id}` | Retrieve details for an individual study space. |
| `GET /spots/search` | Search and filter study spaces. |
| `GET /spots/recommendations` | Retrieve ranked study-space recommendations. |
| `GET /spots/{id}/occupancy` | Retrieve the estimated occupancy level. |
| `POST /spots/{id}/occupancy` | Submit a new occupancy report. |
| `GET /spots/{id}/reviews` | Retrieve reviews for a study space. |
| `POST /spots/{id}/reviews` | Submit a new review. |

The exact endpoint structure will be finalized during implementation.

We will use structured request and response formats, such as JSON, to exchange information between the frontend and backend.

## 7.4 Implementation Challenges

The primary challenge will be ensuring that independently developed components communicate consistently.

We will define the expected inputs, outputs, and responsibilities of each component before integration.

This will allow team members to develop against agreed interfaces rather than relying on assumptions about how another component operates.

**Technical Concepts:**

- Client-server architecture.
- API design.
- HTTP requests and responses.
- JSON serialization.
- Modular software design.
- Component integration.

---

# 8. Data Validation and Reliability

## 8.1 Overview

Since CHUPA will accept information from users, we must ensure that invalid or incomplete submissions do not compromise the application's data.

We intend to implement validation mechanisms throughout the backend.

## 8.2 Technical Approach

The backend will validate incoming information before processing or storing it.

Examples include:

| Input | Validation |
|---|---|
| Occupancy report | Must contain a valid occupancy category. |
| Study space identifier | Must correspond to an existing study space. |
| Review rating | Must fall within the permitted rating range. |
| Review text | Must satisfy defined length restrictions. |
| Geographical coordinates | Must fall within valid latitude and longitude ranges. |
| User preferences | Must contain valid filter values and weights. |

We will also implement appropriate error handling.

For example, if a student attempts to submit an occupancy report for a nonexistent study space, the backend should reject the request and return a meaningful error response.

The frontend will display an appropriate message instead of failing unexpectedly.

**Technical Concepts:**

- Defensive programming.
- Input validation.
- Exception handling.
- Boundary testing.
- Data integrity.
- Error propagation.

---

# 9. Testing and Verification of Complex Functionality

The additional functionality will require more extensive testing than ordinary interface testing.

We intend to write dedicated tests for the algorithms and data management mechanisms introduced by the revised scope.

| Feature | Proposed Tests | Passing Condition |
|---|---|---|
| Recommendation Engine | Supply known study spaces and user preferences. | Locations are ranked according to the calculated scores and mandatory filters. |
| Occupancy Estimation | Supply reports with different timestamps and occupancy levels. | Recent reports influence the estimate more than older reports. |
| Geographical Distance | Calculate distances between known geographical coordinates. | Results are within an acceptable numerical tolerance of expected distances. |
| Concurrent Submissions | Simulate multiple simultaneous occupancy submissions. | All valid submissions are retained without inconsistent data. |
| Persistent Storage | Submit information, restart the backend, and retrieve it again. | Previously saved information remains available. |
| API Communication | Send valid and invalid requests to backend endpoints. | Valid requests receive appropriate responses and invalid requests are handled correctly. |
| Data Validation | Supply missing, malformed, and out-of-range values. | Invalid information is rejected without corrupting stored data. |

We will also conduct integration testing to ensure that the recommendation engine, occupancy estimation system, data management component, and frontend operate correctly together.

---

# 10. Revised Component Ownership

The revised technical scope will be distributed across the existing team structure.

| Component | Owner | Revised Responsibilities |
|---|---|---|
| Frontend and User Interface | Yash Dumra | Interactive map, search interface, filtering controls, recommendation display, and occupancy reporting interface. |
| Backend and Communication | Jack Sun | Server implementation, API endpoints, request handling, and concurrent request management. |
| Data Management and Processing | Yash Kulkarni | Study space data structures, persistent storage, occupancy estimation, and recommendation algorithms. |
| Search and Filtering | Mason Choe | Advanced search, amenity filtering, geographical search, and integration with recommendation results. |
| Integration and Project Coordination | Angad Sidhu | Component integration, interface coordination, development progress, and final system verification. |

Although each component has a designated owner, all team members will collaborate during integration, debugging, and testing.

---

# 11. Implementation Priorities and Feasibility

Given the limited development time, we recognize that implementing every proposed feature simultaneously would introduce unnecessary development risk.

We therefore intend to prioritize the functionality according to its importance to the revised technical scope.

## Priority 1 — Essential Technical Features

These features form the foundation of the revised application:

- Structured study space data management.
- Persistent data storage.
- Client-server communication.
- Advanced search and filtering.
- Multi-criteria recommendation algorithm.
- Community-based occupancy reporting.
- Time-weighted occupancy estimation.

## Priority 2 — Additional Technical Features

These features will be implemented alongside or after the essential functionality:

- Geographical distance calculations.
- Interactive campus mapping.
- Concurrent request handling.
- Expanded review and rating functionality.
- More comprehensive validation and error handling.

## Priority 3 — Additional Improvements

If development time permits, we will investigate:

- Walking-distance routing through an external service.
- Improved recommendation personalization.
- More detailed occupancy visualizations.
- Additional search criteria.
- Improved performance for larger datasets.

Our team will prioritize completing and testing the essential technical functionality before spending significant time on optional interface improvements.

---

# 12. Expected Technical Contributions

The revised scope is intended to demonstrate meaningful software engineering challenges beyond displaying and retrieving static information.

The following table summarizes the major technical contributions we intend to implement.

| Engineering Area | Intended Contribution |
|---|---|
| Algorithm Design | Multi-criteria recommendation ranking and time-weighted occupancy estimation. |
| Data Structures | Structured entities, hash maps, lists, and efficient data retrieval. |
| Mathematical Computation | Geographical distance calculations and weighted numerical estimation. |
| Concurrency | Thread-safe handling of simultaneous user submissions. |
| Persistent Storage | Structured data loading, serialization, and file management. |
| Software Architecture | Modular client-server architecture with defined component interfaces. |
| External Integration | Interactive geographical mapping and potentially routing services. |
| Reliability | Input validation, exception handling, and data integrity. |
| Verification | Algorithm testing, integration testing, concurrency testing, and persistence testing. |

---

# 13. Conclusion

Following our Milestone 1 feedback, we intend to transform CHUPA from a basic study-space directory into a more sophisticated study-space discovery and recommendation platform.

The revised application will not simply display available locations. It will process user preferences, calculate recommendation scores, analyze timestamped occupancy reports, calculate geographical distances, and manage information submitted by multiple users.

These additions introduce meaningful engineering challenges involving algorithm design, mathematical computation, concurrency, persistent data management, and software architecture.

Our team believes that this revised direction provides a substantially stronger technical foundation while remaining aligned with the original purpose of CHUPA:

**No one should lose study time looking for a place to study.**
