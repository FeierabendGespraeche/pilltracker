"""Test data for CI. `sample`: realistic data around today (for the screenshot).
`random`: many random schedules (to compare Swift and JavaScript reminder times)."""
import datetime as dt, json, random, sys

mode = sys.argv[1]
today = dt.date.today()

def ts(day, hm):
    h, m = map(int, hm.split(":"))
    return int(dt.datetime(day.year, day.month, day.day, h, m).timestamp() * 1000)

if mode in ("sample", "store"):
    days = 30 if mode == "sample" else 45
    start = (today - dt.timedelta(days=days)).isoformat()
    meds = [
        {"id": "m1", "name": "Ramipril", "type": "medication", "form": "tablet_scored", "dose": "1 Tablette 5 mg", "note": "nach dem Essen", "color": "#3D72F0",
         "schedule": {"kind": "daily", "times": ["07:30", "19:30"], "weekdays": [], "intervalDays": 2}},
        {"id": "m2", "name": "Vitamin D3", "type": "supplement", "form": "softgel", "dose": "1000 IE", "note": "zum Essen", "color": "#E8A92B",
         "schedule": {"kind": "daily", "times": ["08:00"], "weekdays": [], "intervalDays": 2}},
        {"id": "m3", "name": "Magnesium", "type": "supplement", "form": "tablet_round", "dose": "400 mg", "note": "", "color": "#26A06E",
         "schedule": {"kind": "daily", "times": ["21:00"], "weekdays": [], "intervalDays": 2}},
        {"id": "m5", "name": "Omega-3", "type": "supplement", "form": "capsule", "dose": "2 Kapseln", "note": "zum Mittagessen", "color": "#3AB0C4",
         "schedule": {"kind": "weekdays", "times": ["12:30"], "weekdays": [1, 2, 3, 4, 5], "intervalDays": 2}},
        {"id": "m4", "name": "Ibuprofen", "type": "medication", "form": "tablet_oval", "dose": "400 mg", "note": "", "color": "#DE587A",
         "schedule": {"kind": "asneeded", "times": [], "weekdays": [], "intervalDays": 2}},
    ]
    for m in meds:
        m.update({"startDate": start, "endDate": "", "remind": True, "active": True})
    random.seed(1)
    log = []
    for n in range(-days, 0):
        day = today + dt.timedelta(days=n)
        for m in meds[:4]:
            if m["schedule"]["kind"] == "weekdays" and day.isoweekday() not in m["schedule"]["weekdays"]:
                continue
            for t in m["schedule"]["times"]:
                if random.random() < (0.9 if mode == "sample" else (1.0 if n >= -12 else 0.93)):
                    log.append({"id": f"l{len(log)}", "medId": m["id"], "medName": m["name"], "dose": m["dose"], "type": m["type"],
                                "slot": day.isoformat() + "T" + t, "takenAt": ts(day, t) + random.randint(-5, 30) * 60000,
                                "status": "taken", "source": "app"})
    if mode == "sample":
        log.append({"id": "lt", "medId": "m1", "medName": "Ramipril", "dose": "1 Tablette 5 mg", "type": "medication",
                    "slot": today.isoformat() + "T07:30", "takenAt": ts(today, "07:41"), "status": "taken", "source": "notification"})
    else:
        # App Store screenshots: everything due so far today was taken, a bit after the planned time
        now = dt.datetime.now()
        for m in meds[:4]:
            if m["schedule"]["kind"] == "weekdays" and today.isoweekday() not in m["schedule"]["weekdays"]:
                continue
            for t in m["schedule"]["times"]:
                if ts(today, t) + 15 * 60000 < now.timestamp() * 1000:
                    log.append({"id": f"t{len(log)}", "medId": m["id"], "medName": m["name"], "dose": m["dose"], "type": m["type"],
                                "slot": today.isoformat() + "T" + t, "takenAt": ts(today, t) + random.randint(2, 12) * 60000,
                                "status": "taken", "source": random.choice(["app", "notification"])})
        log.append({"id": "px", "medId": "m4", "medName": "Ibuprofen", "dose": "400 mg", "type": "medication", "slot": None,
                    "takenAt": ts(today - dt.timedelta(days=2), "16:20"), "status": "taken", "source": "app"})
    data = {"version": 1, "meds": meds, "log": log,
            "settings": {"repeatEnabled": True, "repeatMinutes": 15, "maxRepeats": 3, "snoozeMinutes": 15,
                         "language": sys.argv[2] if len(sys.argv) > 2 else "de", "termsAccepted": 1}}
else:
    random.seed(7)
    def rand_time():
        return random.choice(["02:30", "07:00", "08:15", "12:00", "19:45", "23:59", "00:00",
                              "%02d:%02d" % (random.randint(0, 23), random.choice([0, 5, 30, 45]))])
    meds = []
    for i in range(16):
        kind = random.choice(["daily", "weekdays", "interval", "asneeded"])
        start = dt.date(2026, 10, 1) + dt.timedelta(days=random.randint(0, 120))
        end = random.choice(["", "", (start + dt.timedelta(days=random.randint(10, 300))).isoformat()])
        meds.append({"id": f"m{i}", "name": f"Mittel {i}", "color": "#3D72F0",
                     "schedule": {"kind": kind, "times": sorted({rand_time() for _ in range(random.randint(1, 3))}),
                                  "weekdays": sorted(random.sample(range(1, 8), random.randint(1, 4))),
                                  "intervalDays": random.randint(1, 9)},
                     "startDate": start.isoformat(), "endDate": end,
                     "remind": random.random() > .15, "active": random.random() > .1})
    data = {"version": 1, "meds": meds, "log": [], "settings": {}}
print(json.dumps(data, ensure_ascii=False))
