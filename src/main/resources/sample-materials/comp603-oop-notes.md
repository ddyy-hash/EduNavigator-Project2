# COMP603 Notes: Object-Oriented Programming in Java

## Encapsulation

Encapsulation keeps an object's state private and exposes behaviour through methods. In Java, fields are declared `private` and changed only through methods that check the new value. For example, a `BankAccount` class keeps `balance` private and offers `deposit(amount)` and `withdraw(amount)`, which reject negative amounts and overdrafts. Because no other class can assign the field directly, the object can never enter an invalid state, and the internal representation can change without breaking callers.

## Abstraction

Abstraction means showing what an object does while hiding how it does it. Java supports abstraction with interfaces and abstract classes. An interface such as `Repository<T>` declares operations like `findAll()` and `save(item)`; one implementation can store data in JSON files and another in a database, and the calling code does not change. An abstract class can share code and state between subclasses while leaving some methods `abstract` for the subclasses to complete.

## Inheritance

Inheritance lets a subclass reuse and extend the fields and methods of a superclass using `extends`. A subclass should only inherit when it truly is a kind of the superclass (the "is-a" test): a `Teacher` is a `User`, but a `Course` is not a `List`. Java classes have a single superclass but may implement many interfaces. Overusing inheritance creates fragile hierarchies; when the relationship is "has-a", composition is usually better.

## Polymorphism

Polymorphism allows one call to behave differently depending on the object's run-time type. If `Question` declares `grade(answer)` and `MultipleChoiceQuestion`, `TrueFalseQuestion` and `ShortAnswerQuestion` override it, the practice code can call `question.grade(answer)` without knowing which kind of question it holds. This is dynamic dispatch. Method overloading (same name, different parameters) is a separate, compile-time form of polymorphism.

## Composition and collections

Objects are often built from other objects. A `Course` composes its `KnowledgePoint` objects: they are created with the course and have no meaning without it. Java collections support these relationships: `List` keeps order and allows duplicates, `Set` rejects duplicates, and `Map` stores values by key, for example a map from knowledge point ID to progress.
