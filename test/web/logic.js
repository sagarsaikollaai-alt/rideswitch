// node test/web/logic.js
const assert = require("assert"), { trip, clock, title, Flow } = require("../../web/core.js");
const a = { name: "Meerpet, Hyderabad & co", lat: 17.3217, lng: 78.529 }, b = { name: "Koti", lat: 17.385, lng: 78.4867 };
const u = new URL(trip(0, a, b)); assert.equal(u.host, "m.uber.com"); assert.deepEqual(JSON.parse(u.searchParams.get("pickup")), { addressLine1: "Meerpet", addressLine2: "Hyderabad & co", latitude: 17.3217, longitude: 78.529 }); assert.equal(JSON.parse(u.searchParams.get("drop[0]")).addressLine1, "Koti");
assert.equal(trip(1, a, b), "https://book.olacabs.com/?lat=17.3217&lng=78.529&drop_lat=17.385&drop_lng=78.4867");
assert.equal(clock(0) + clock(65) + clock(600), "0:001:0510:00");
let f = new Flow(null, 60);
assert(!f.tab("choose") && f.screen === "home"); f.opened(); assert.equal(f.screen, "choose"); f.pick(0); f.request(100);
assert(f.screen === "waiting" && f.on === 0 && !f.tick(159, false) && !f.tick(161, true) && f.tick(160, false) && f.screen === "switching" && !f.tick(200, false));
f.back(165); assert(f.screen === "waiting" && f.askSecond === 125 && !f.tick(224, false) && f.tick(225, false));
f.goAndCancel(226); assert(f.cancelling && f.shown === 0 && f.on === 0); f = new Flow(JSON.parse(JSON.stringify(f)), 60); assert.equal(f.on, 0);
f.switched(230); assert(f.on === null && f.shown === 1 && title(f.log[0]) === "Uber to Ola" && f.log[0].seconds === 130);
f.request(240); f.accepted(250); assert(f.found === 1 && title(f.log[1]) === "Ola accepted"); f.rideDone(); assert(f.screen === "rides" && f.found === null);
f.pick(1); f.request(300); f.leave(310); assert(title(f.log[2]) === "Left Ola" && f.screen === "home"); f.accepted(320); assert.equal(f.log.length, 3);
console.log("logic ok");
