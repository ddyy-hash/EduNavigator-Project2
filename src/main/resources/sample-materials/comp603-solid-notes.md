# COMP603 Notes: SOLID Design Principles

## Single Responsibility Principle (SRP)

A class should have one reason to change. A console menu class that also parses JSON, calls an HTTP API and calculates statistics has several reasons to change. Splitting it into a user-interface class, service classes and repository classes means a change to file storage does not touch the menu code.

## Open/Closed Principle (OCP)

Software entities should be open for extension but closed for modification. New behaviour should be added by writing new classes rather than editing tested ones. For example, new early-warning rules can be added by implementing a `WarningRule` interface instead of adding another branch to a long `if` statement.

## Liskov Substitution Principle (LSP)

Objects of a subclass must be usable wherever the superclass is expected without breaking correctness. If code works with a `User`, it must also work when given a `Student` or a `Teacher`. A subclass that throws an exception for a method its superclass supports, or that silently ignores required behaviour, violates LSP.

## Interface Segregation Principle (ISP)

Clients should not be forced to depend on methods they do not use. Several small, focused interfaces are better than one large interface. A read-only report generator should depend on an interface with `findAll()` only, not on one that also exposes delete and update operations.

## Dependency Inversion Principle (DIP)

High-level modules should not depend on low-level modules; both should depend on abstractions. A tutoring service depends on an `AiTutor` interface rather than on a concrete HTTP client, and a study service depends on a `PracticeRepository` interface rather than on a JSON file class. The concrete objects are created once and passed in through constructors (dependency injection), so tests can pass in fakes and Project 2 can replace JSON files with an embedded Derby database.

## Applying SOLID with design patterns

Common patterns support these principles: the Strategy pattern selects interchangeable algorithms (such as different document readers), the Factory pattern hides which subclass is created, and the Repository pattern isolates data access. SOLID principles are guidelines, not rules: a small program does not need an interface for every class, and too many layers make code harder to read.
