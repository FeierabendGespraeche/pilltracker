"""Test data for CI. `sample`: realistic data around today (for the screenshot).
`random`: many random schedules (to compare Swift and JavaScript reminder times)."""
import datetime as dt, json, random, sys

mode = sys.argv[1]
today = dt.date.today()

def ts(day, hm):
    h, m = map(int, hm.split(":"))
    return int(dt.datetime(day.year, day.month, day.day, h, m).timestamp() * 1000)

if mode == "sample":
    start = (today - dt.timedelta(days=30)).isoformat()
    meds = [
        {"id": "m1", "name": "Ramipril", "type": "medication", "dose": "1 Tablette 5 mg", "note": "morgens", "color": "#3D72F0",
         "schedule": {"kind": "daily", "times": ["07:30", "19:30"], "weekdays": [], "intervalDays": 2}},
        {"id": "m2", "name": "Vitamin D3", "type": "supplement", "dose": "1000 IE", "note": "zum Essen", "color": "#E8A92B",
         "schedule": {"kind": "daily", "times": ["08:00"], "weekdays": [], "intervalDays": 2}},
        {"id": "m3", "name": "Magnesium", "type": "supplement", "dose": "400 mg", "note": "", "color": "#26A06E",
         "schedule": {"kind": "daily", "times": ["21:00"], "weekdays": [], "intervalDays": 2}},
        {"id": "m4", "name": "Ibuprofen", "type": "medication", "dose": "400 mg", "note": "", "color": "#DE587A",
         "schedule": {"kind": "asneeded", "times": [], "weekdays": [], "intervalDays": 2}},
    ]
    for m in meds:
        m.update({"startDate": start, "endDate": "", "remind": True, "active": True})
    random.seed(1)
    log = []
    for n in range(-30, 0):
        day = today + dt.timedelta(days=n)
        for m in meds[:3]:
            for t in m["schedule"]["times"]:
                if random.random() < 0.9:
                    log.append({"id": f"l{len(log)}", "medId": m["id"], "medName": m["name"], "dose": m["dose"], "type": m["type"],
                                "slot": day.isoformat() + "T" + t, "takenAt": ts(day, t) + random.randint(-5, 30) * 60000,
                                "status": "taken", "source": "app"})
    log.append({"id": "lt", "medId": "m1", "medName": "Ramipril", "dose": "1 Tablette 5 mg", "type": "medication",
                "slot": today.isoformat() + "T07:30", "takenAt": ts(today, "07:41"), "status": "taken", "source": "notification"})
    data = {"version": 1, "meds": meds, "log": log,
            "settings": {"repeatEnabled": True, "repeatMinutes": 15, "maxRepeats": 3, "snoozeMinutes": 15}}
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
