package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.test;

/**
 * The lines strung in the world - a pole's wires, a zipline's cables, a ropeway's ropes - go bright and dark with the room
 * they hang in (client/LineLight). Their light was looked up once a second with their shape, and a lamp switched on or off
 * beside one left it as it was for up to that long (found in Nookworks' rope, 2026-12-16).
 */
final class LineLightTests {
    static void register() {
        // bodies, not method references: they name client classes, loaded only when a test runs (CordDrawn says why)
        test("a_pole_s_wires_go_bright_and_dark_with_the_room", 200, helper -> LinesLit.wires(helper));
        test("a_zipline_s_cable_goes_bright_and_dark_with_the_room", 200, helper -> LinesLit.zipline(helper));
        test("a_ropeway_s_ropes_go_bright_and_dark_with_the_room", 200, helper -> LinesLit.ropeway(helper));
    }
}
