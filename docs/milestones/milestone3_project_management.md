# CHUPA
### Campus Hub for Uncrowded Places & Availability

*A collaborative software project dedicated to helping UBC students find the right place to study.*

> **Our Mission:** No one should lose study time looking for a place to study.
> <img width="2720" height="1120" alt="chupa_logo_concept" src="https://github.com/user-attachments/assets/71d48851-c0ba-48ad-95f3-fc5ae16f6790" />


---

## Table of Contents

1. [Project Coordination](#1-project-coordination)
   - [Team Coordination](#11-team-coordination)
   - [Project Management Practices](#12-project-management-practices)
   - [Meetings and Communication](#13-meetings-and-communication)
2. [Communication and Development Tools](#2-communication-and-development-tools)
   - [Instagram](#21-instagram--primary-communication)
   - [Email](#22-email--file-sharing-and-documentation)
   - [Phone Calls and Text Messages](#23-phone-calls-and-text-messages--backup-communication)
   - [GitHub](#24-github--version-control-and-collaboration)
3. [Component Ownership](#3-component-ownership)
4. [Development Timeline](#4-development-timeline)
5. [Verification and Quality Assurance](#5-verification-and-quality-assurance)
   - [Requirement Verification](#51-requirement-verification)
   - [Testing Strategy](#52-testing-strategy-and-acceptance-criteria)
   - [Code Reviews and Inspections](#53-code-reviews-and-inspections)
   - [Formal Verification](#54-formal-verification)
   - [Code Inspection Criteria](#55-code-inspection-criteria)
   - [Integration into Development](#56-integration-into-development)

---

# 1. Project Coordination

## 1.1 Team Coordination

Our team follows a collaborative approach to task allocation. Rather than having the project manager independently assign every responsibility, team members collectively discuss upcoming tasks and determine how the work should be distributed.

Tasks are generally assigned according to each member's designated role, although members are encouraged to volunteer for additional responsibilities based on their strengths, interests, and the project's needs.

**Angad Sidhu — Project Manager** oversees the team's overall progress, monitors individual responsibilities, and reviews completed work to ensure that the project remains on schedule.

**Justification:** This approach encourages collaboration and allows team members to contribute according to their strengths and interests. It also promotes individual ownership while maintaining accountability through project management oversight.

## 1.2 Project Management Practices

Our team emphasizes open communication, collaborative decision-making, and individual accountability.

All members are encouraged to contribute ideas and provide feedback regardless of their assigned roles. Even when discussing development-related tasks, designers and the project manager are encouraged to share their perspectives.

The team generally aims to reach a consensus before implementation begins. However, the individual responsible for a particular component retains the authority to determine its implementation, taking the team's suggestions into consideration.

Angad oversees development progress, ensures that milestone requirements are being addressed, and reviews completed work before submission.

**Justification:** This approach allows us to benefit from different perspectives while maintaining clear individual accountability. It also gives members the independence to make decisions within their areas of responsibility without requiring constant approval from the entire team.

## 1.3 Meetings and Communication

Our team organizes meetings around members' academic schedules and project requirements.

Our meeting structure consists of the following:

- **Milestone Planning:** Whenever a new milestone is assigned, the team meets to review its requirements, establish an implementation strategy, and distribute responsibilities.
- **Weekly Progress Meetings:** We aim to meet at least once per week to discuss individual progress, identify challenges, and coordinate upcoming tasks.
- **Additional Meetings:** Further meetings are organized whenever important issues require more detailed discussion.
- **Asynchronous Communication:** Smaller questions, progress updates, and routine discussions are generally handled through our group chat.

Meetings are collaborative, with all members encouraged to participate equally. Rather than following a rigid agenda, discussions generally focus on milestone requirements, current progress, and challenges encountered during development.

Angad ensures that all relevant topics are covered and that discussions remain aligned with the project's objectives.

**Justification:** This flexible structure maintains consistent communication without placing unnecessary demands on members' schedules. Milestone planning ensures that everyone understands their responsibilities, while weekly meetings allow us to identify problems before they become more significant.

---

# 2. Communication and Development Tools

Our team uses a combination of communication platforms and development tools to coordinate tasks, share information, and collaborate on CHUPA's implementation.

Each tool serves a specific purpose within our workflow.

## 2.1 Instagram — Primary Communication

Instagram serves as our primary platform for day-to-day communication, progress updates, and meeting coordination.

We selected Instagram over alternatives such as Discord and WhatsApp because all team members already use it regularly and are familiar with its features.

**Justification:** Using a platform that everyone already checks frequently reduces communication delays and makes collaboration more convenient. Its familiarity also eliminates the need to introduce an additional communication platform.

## 2.2 Email — File Sharing and Documentation

Email is used to distribute files, attachments, and longer written information that may be less convenient to communicate through instant messaging.

It also provides an organized record of important documents and project-related information.

**Justification:** Email allows us to distribute larger amounts of information and maintain accessible records of important documents. It also prevents essential files from becoming buried among casual conversations in our group chat.

## 2.3 Phone Calls and Text Messages — Backup Communication

Team members have exchanged phone numbers to establish an additional method of communication when necessary.

Phone calls and text messages are particularly useful when an urgent issue requires immediate attention or when a team member is unavailable through Instagram.

**Justification:** Having a direct alternative reduces our dependence on a single communication platform and allows us to address time-sensitive issues more effectively.

## 2.4 GitHub — Version Control and Collaboration

Our team uses a shared GitHub repository to manage CHUPA's development.

Team members work on separate branches, allowing them to develop assigned components independently without interfering with the main codebase.

Our development workflow follows this general process:

1. **Development:** A team member implements their assigned functionality on a separate branch.
2. **Notification:** Once the work is complete, the responsible member notifies the team through Instagram.
3. **Peer Review:** Other members review the implementation and identify errors, missing requirements, or potential improvements.
4. **Revision:** The responsible member addresses the feedback and makes the necessary corrections.
5. **Final Review:** Angad oversees the final checks to ensure that milestone requirements have been addressed.

**Alternatives Considered:** Sharing code through email, maintaining separate copies of files, and using alternative version control platforms.

**Justification:** GitHub provides version control, tracks individual contributions, and supports collaborative development through a shared repository.

Branching allows members to work independently while reducing the risk of unfinished changes disrupting the main project. Peer reviews provide an additional opportunity to identify errors, while the project manager's final review establishes accountability before submission.

---

# 3. Component Ownership

To establish clear accountability and minimize duplicated work, each major component of CHUPA's architecture has one designated owner.

Component owners are responsible for implementing their assigned functionality, ensuring that it operates correctly, and resolving issues that arise during development.

Although ownership is assigned individually, all members are expected to collaborate when necessary, particularly during integration and troubleshooting.

## 3.1 Ownership Matrix

| Component | Owner | Primary Responsibilities |
|:--|:--|:--|
| **User Interface (Client)** | Yash Dumra | Implement the user-facing interface, allowing students to browse study spaces, view relevant information, and interact with the application. |
| **Server and Client–Server Communication** | Jack Sun | Implement server-side functionality and establish communication between the client and server. |
| **Study Space Data Management** | Yash Kulkarni | Implement data management, including reading study space information from files, organizing datasets, and providing access to relevant information. |
| **Study Space Search and Filtering** | Mason Choe | Implement search and filtering functionality based on criteria such as location, availability, and amenities. |
| **Application Integration and Project Coordination** | Angad Sidhu | Oversee component integration, coordinate development progress, and ensure that the application functions as a complete system. |

## 3.2 Ownership Rationale

Assigning one primary owner to each component establishes clear accountability and reduces the likelihood of duplicated work.

Responsibilities are distributed across the team so that each developer can focus on a manageable portion of the application.

Component owners will communicate regularly regarding dependencies, interfaces, and implementation details to minimize integration conflicts.

All members will contribute to testing and reviewing the application, regardless of whether they are the primary owner of a particular component.

---

# 4. Development Timeline

With approximately two weeks remaining until the project deadline, our team must prioritize essential functionality, coordinate development efficiently, and reserve sufficient time for testing and integration.

The following timeline outlines our planned development schedule.

## 4.1 Development Schedule

| Timeline | Phase | Primary Objectives |
|:--|:--|:--|
| **Days 1–2** | Planning and Prioritization | Finalize requirements, select study spaces, and establish the technology stack. |
| **Days 3–4** | Design and Architecture | Create wireframes, define the data model, and establish component interfaces. |
| **Days 5–9** | Implementation and Integration | Develop frontend and backend functionality, populate datasets, and integrate components. |
| **Days 10–11** | Testing and Quality Assurance | Conduct automated, manual, usability, and integration testing. |
| **Days 12–13** | Finalization and Presentation | Complete documentation, finalize the README, and prepare the demonstration. |
| **Day 14** | Contingency Buffer | Address unexpected delays, unresolved bugs, and outstanding issues. |

## 4.2 Phase Breakdown

### Days 1–2: Planning and Prioritization

Our first priority is to establish which features are essential to the prototype and which can be treated as additional improvements.

Potential core features include:

- A rating system for study spaces.
- An interactive map displaying study locations.
- Search and filtering functionality.
- An occupancy visualization or live occupancy graph.

Potential additional features include:

- Study space photographs.
- Detailed descriptions.
- User accounts.

We will also identify the study spaces included in our initial prototype. These should include both popular locations, such as Irving K. Barber Learning Centre, and less commonly known spaces, such as classrooms and cafés.

Our initial target is approximately **15–20 study spaces**.

Finally, the team will reach a consensus on the technology stack. Potential technologies include HTML, Java, and Firebase. We will prioritize technologies that members are already familiar with to avoid unnecessary learning overhead within the limited development timeline.

### Days 3–4: Design and Architecture

Once the requirements and technology stack are established, we will begin designing the application's structure.

**Wireframing**

We will create wireframes to establish the layout and organization of the application.

The initial design will include:

- A study space listing with search and filtering controls.
- Individual study space information pages.
- A review display.
- Functionality for submitting new reviews.

**Data Model Design**

We will define the application's data model by identifying the information that must be stored and the appropriate data types for each field.

For example, a study space might contain a name stored as text, operating hours, available amenities, and review information.

Establishing the data model early is important because inconsistencies in data structures can create unnecessary complications during implementation and integration.

### Days 5–9: Implementation and Integration

This phase represents the primary development period.

Our objective is to complete the majority of implementation within the first four days and reserve the remaining time for integration and debugging.

**Backend Development**

The backend will manage study space information and provide the necessary functionality for the frontend to retrieve and modify data.

Planned functionality includes:

- Retrieving the complete list of study spaces.
- Retrieving individual study space details.
- Submitting and validating new reviews.
- Storing review information and associating it with the appropriate study space.

The backend will initially be populated with real UBC study spaces, including Irving K. Barber Learning Centre, Koerner Library, and the Nest.

For example, when a student opens the application, the backend returns the available study spaces. When a student submits a review, the server validates the information and saves it to the corresponding location.

We will prioritize populating the application with sufficient study spaces and sample reviews to ensure that the prototype provides a meaningful demonstration experience.

**Frontend Development**

The frontend will provide students with an interface for interacting with study space information.

Planned functionality includes:

- Browsing available study spaces.
- Searching and filtering locations.
- Viewing individual study space details.
- Reading existing reviews.
- Submitting new reviews.

For example, a student should be able to filter for quiet study spaces with electrical outlets, select a suitable location, and submit a review.

We will also account for loading states, error messages, and empty search results to ensure that the interface remains usable in different situations.

**Integration**

Once individual components have reached a functional state, we will integrate them into a complete application.

Particular attention will be given to client-server communication, data consistency, and compatibility between independently developed components.

We will use the remaining integration time to resolve bugs and address any inconsistencies discovered during testing.

### Days 10–11: Testing and Quality Assurance

By this stage, we expect the prototype to be functionally complete.

Team members will conduct comprehensive testing across the application's features and report any issues that arise.

We also plan to distribute the prototype to friends and fellow CPEN 221 students to obtain additional feedback and identify problems that may have been overlooked during internal testing.

Feedback will be used to prioritize bug fixes and improve the application's usability.

### Days 12–13: Finalization and Presentation

Once the main functionality has been tested, the team will focus on final documentation and presentation preparation.

Our objectives include:

- Completing the project README.
- Reviewing the application's implementation and functionality.
- Resolving remaining high-priority issues.
- Preparing a demonstration of the application's core features.
- Ensuring that the final prototype is ready for submission.

### Day 14: Contingency Buffer

The final day is reserved as a contingency period.

This provides additional time to address unexpected delays, resolve outstanding bugs, and complete any unfinished requirements without compromising the overall submission.

---

# 5. Verification and Quality Assurance

Ensuring that CHUPA satisfies its requirements is an important part of our development process.

Our team will use a combination of automated testing, manual testing, integration testing, and peer reviews to evaluate both the technical correctness and practical usability of the application.

We believe that relying on a single verification method would be insufficient. Automated tests may overlook usability and visual issues, while manual testing may fail to identify certain errors in the underlying implementation.

Our verification strategy therefore combines multiple approaches.

## 5.1 Requirement Verification

Each requirement in our finalized requirements document will be evaluated using an appropriate verification method.

Our primary methods include:

| Verification Method | Purpose |
|:--|:--|
| **Automated Testing** | Verify that individual functions and components produce expected results. |
| **Manual Testing** | Evaluate interactive functionality, navigation, and visual presentation. |
| **Integration Testing** | Confirm that independently developed components communicate and function correctly together. |
| **Peer Reviews** | Identify implementation errors, missing requirements, and opportunities for improvement. |

**Automated Testing**

Developers will write tests for individual functions and components using normal inputs, invalid inputs, and edge cases.

**Manual and Usability Testing**

Team members will interact with the application as regular users, testing buttons, navigation, search functionality, and other interactive features.

We will also evaluate the interface on computers, phones, and tablets to ensure that it adapts appropriately to different screen sizes.

**Integration Testing**

We will verify that individual components operate correctly when connected.

For example, searching for a study space should retrieve the appropriate information from the backend and display the expected results in the frontend.

**Peer Reviews**

Completed implementations will be reviewed by other team members. Any identified problems will be communicated to the responsible component owner and resolved before the work is considered complete.

**Justification:** Combining multiple verification methods allows us to evaluate both the technical correctness and practical usability of CHUPA. Automated testing helps identify functional errors, while manual testing helps identify visual, usability, and device compatibility issues.

*The exact verification method for each individual requirement will be documented once our requirements document has been finalized. Any requirements that cannot be verified will include an appropriate justification.*

## 5.2 Testing Strategy and Acceptance Criteria

Our developers will primarily be responsible for writing and conducting automated tests, including unit tests, integration tests, and edge-case tests.

These tests will verify that individual functions behave correctly, components communicate properly, and unexpected inputs are handled without causing failures.

Our designers will primarily focus on manual functionality and usability testing, including navigation, information display, and responsiveness across different devices.

The following table outlines potential acceptance tests for our prototype.

| Requirement | Test Procedure | Passing Condition |
|:--|:--|:--|
| **Display Study Spaces** | Load a test dataset containing 10 study spaces. | All 10 study spaces are displayed correctly. |
| **Search Study Spaces** | Search for a location known to exist in the dataset. | The expected study space appears in the results. |
| **Filter by Amenities** | Filter a dataset to display only locations with electrical outlets. | Every displayed location has outlets, and all matching locations are included. |
| **Display Study Space Information** | Select a study space with known operating hours and amenities. | The displayed information matches the dataset. |
| **Client-Server Communication** | Request study space information through the website. | The server responds successfully and the correct information appears in the frontend. |
| **Responsive Interface** | Open the website on computers, phones, and tablets. | Content remains readable and usable without unintended overflow or inaccessible controls. |

These examples will be refined once the team finalizes the application's requirements and confirms the exact functionality included in the prototype.

**Justification:** Defining specific test procedures and passing conditions allows us to evaluate correctness objectively rather than relying on whether a feature simply appears to work.

## 5.3 Code Reviews and Inspections

Our team will conduct peer reviews throughout development to ensure that completed implementations meet their specifications.

The review process follows these steps:

1. A component owner completes an assigned feature.
2. The owner notifies the team through Instagram.
3. Other members review and test the implementation.
4. Identified issues and suggested improvements are communicated to the owner.
5. The owner makes the necessary corrections.
6. The updated implementation is reviewed again until the team is satisfied.

From a technical perspective, developers will focus on verifying that the implementation behaves as expected and satisfies its specifications.

Designers will focus primarily on functionality, usability, and visual presentation.

Angad will conduct the final review before each milestone submission to ensure that all relevant requirements have been addressed.

**Justification:** Having multiple members review completed work allows us to identify problems from different perspectives. Developers can evaluate technical correctness, while designers can identify issues affecting the user experience. This collaborative process reduces the likelihood that significant errors will be overlooked.

## 5.4 Formal Verification

At this stage, our team does not plan to use formal mathematical proofs as a primary method of verifying CHUPA's requirements.

Instead, we intend to rely on automated tests, integration tests, manual usability testing, and code reviews to verify that the application behaves as intended.

**Justification:** CHUPA is primarily an interactive application involving user interfaces, study space data, and communication between software components. For the requirements currently under consideration, practical testing is more suitable for evaluating whether the application performs as expected.

This decision may be reconsidered if we introduce functionality that requires formal verification of a particular property.

## 5.5 Code Inspection Criteria

During code reviews, our team will examine the following aspects of the implementation:

| Inspection Area | What We Will Evaluate |
|:--|:--|
| **Correctness** | Whether implemented functions produce expected results and satisfy their requirements. |
| **Functionality** | Whether buttons, filters, navigation, and other interactive elements behave as intended. |
| **Error Handling** | Whether unexpected inputs and missing information are handled without causing application failures. |
| **Integration** | Whether individual components communicate and operate correctly together. |
| **Usability** | Whether users can navigate the application and access information without unnecessary confusion. |
| **Visual Consistency** | Whether the website maintains a consistent appearance and adapts to different screen sizes. |

Developers will primarily inspect the technical aspects of the implementation, while designers will evaluate the user-facing functionality and presentation.

**Justification:** Examining both the internal implementation and the user-facing experience ensures that CHUPA is not only technically correct but also practical and accessible to its intended users.

## 5.6 Integration of Verification into Development

Testing will be conducted periodically throughout development rather than being postponed until the final stages of the project.

Our verification workflow will follow these general practices:

- **During Development:** Developers will run automated tests as individual features and components are implemented.
- **After Significant Changes:** Relevant tests will be repeated to identify regressions or unexpected behaviour.
- **Before Major Merges:** Changes will be reviewed and tested before being integrated into the main branch.
- **During Integration:** Components will be tested together to verify client-server communication and overall application functionality.
- **Before Submission:** A comprehensive testing round will evaluate whether the completed application satisfies its requirements.

Testing will be concentrated at meaningful development milestones rather than requiring extensive testing after every minor change.

### Team Testing Responsibilities

| Team Members | Primary Responsibilities |
|:--|:--|
| **Developers — Jack Sun and Yash Kulkarni** | Write and execute automated tests, including unit tests, integration tests, and edge-case tests. |
| **Designers — Yash Dumra and Mason Choe** | Conduct manual functionality and usability testing, including navigation, information display, and responsiveness across different devices. |
| **Project Manager — Angad Sidhu** | Oversee the overall verification process and conduct final reviews to confirm that project requirements have been addressed. |

Although responsibilities are divided according to team roles, every member is encouraged to identify, report, and help resolve problems throughout development.

**Justification:** Integrating verification into the development process allows us to identify problems early, when they are generally easier to resolve.

Dividing responsibilities according to individual roles also allows us to use the team's strengths effectively. Developers focus on the internal correctness of the application, while designers evaluate its functionality and user experience.

This approach balances software reliability with our limited development time and prevents testing from becoming a last-minute responsibility.

---

## Closing Statement

Through collaborative project management, clearly defined component ownership, structured development milestones, and continuous verification, our team aims to deliver a functional and reliable CHUPA prototype.

Our development approach emphasizes individual accountability without sacrificing collaboration, ensuring that every member contributes toward a common objective:

**Making it easier for UBC students to find their next great study spot.**

---

*CHUPA — Campus Hub for Uncrowded Places & Availability*  
*University of British Columbia | Computer Engineering*
