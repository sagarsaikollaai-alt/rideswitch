import XCTest

/// Presses through the app on a simulator and keeps a picture of each screen. It never requests a real ride.
final class FlowTests: XCTestCase {
    var app: XCUIApplication!
    @MainActor private func shot(_ n: String) { let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot()); a.name = n; a.lifetime = .keepAlways; add(a) }
    @MainActor private func press(_ s: String, wait: Double = 15, file: StaticString = #filePath, line: UInt = #line) { let b = app.buttons[s].firstMatch; XCTAssert(b.waitForExistence(timeout: wait), "no button: " + s, file: file, line: line); guard b.exists else { return }
        for _ in 0..<10 where !b.isHittable { usleep(500_000) }
        // While a web page is busy, the test robot cannot always look a button up. Then touch its place on the screen, as a finger would. The next check shows whether it worked.
        if !b.isHittable && app.frame.contains(b.frame) { b.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap() } else { b.tap() }
    }
    @MainActor private func sees(_ s: String, wait: Double = 15, file: StaticString = #filePath, line: UInt = #line) { XCTAssert(app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", s)).firstMatch.waitForExistence(timeout: wait), "not shown: " + s, file: file, line: line) }

    @MainActor func testWholeTrip() {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchArguments = ["-tripFrom", "Meerpet, Hyderabad", "-tripTo", "Koti, Hyderabad", "-tripAt", "17.3217,78.529,17.385,78.4867", "-waitLimit", "40"]
        app.launch()
        sees("Test version"); shot("1-home")
        press("Find a ride"); sees("Enter a trip first."); press("Find my ride"); sees("Enter where you want to go.")
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Go again'")).firstMatch.tap(); sees("Trip sent to both"); shot("2-choose")
        press("open-Ola"); sees("book.olacabs.com"); sleep(12); shot("3-ola")
        press("tab-Uber"); sees("m.uber.com"); sees("Log in to see ride options", wait: 40); shot("4-uber")
        press("More"); XCTAssert(app.buttons["Copy drop address"].waitForExistence(timeout: 5)); shot("5-more"); press("Copy drop address")
        press("I requested a ride"); sees("I'll buzz you at"); shot("6-waiting")
        press("See Uber's page"); sees("Waiting on Uber"); press("Back")
        press("Go and cancel on Uber", wait: 60); sees("Cancel on this page"); press("Switch to Ola"); shot("7-switch")
        press("Cancelled, open Ola"); press("I requested a ride"); press("Captain accepted"); sees("Follow your captain on Ola"); press("Ride done")
        sees("Uber to Ola"); sees("Ola accepted"); shot("8-rides")
        press("About this test version"); sees("not made by or connected"); press("Close"); press("Home"); sees("Waited"); shot("9-home-again")
    }
}
