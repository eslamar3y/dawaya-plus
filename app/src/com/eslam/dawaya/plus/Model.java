package com.eslam.dawaya.plus;

public class Model {

    /** One person's own cabinet. Everything he records belongs to exactly one profile. */
    public static class Profile {
        public long id = 0;
        public String name = "";
        public String createdAt = "";
    }

    public static class Med {
        public long id = 0;
        public String name = "";
        public String dose = "";
        public int mode = 0;          // 0 = fixed times, 1 = every N hours
        public int everyHours = 8;
        public int weekdays = 127;    // bit 0 = Sunday ... bit 6 = Saturday
        public String startDate = ""; // yyyy-MM-dd
        public String trackFrom = ""; // yyyy-MM-dd, empty = count from startDate
        public String pausedUntil = ""; // yyyy-MM-dd, 9999-12-31 = until resumed, empty = running
        public int durationDays = 0;  // 0 = no end
        public String endDate = "";   // yyyy-MM-dd or empty
        public double inventoryLeft = 0;   // units, may be fractional (half a tablet)
        public double unitsPerDose = 1;    // how much of the stock one dose takes
        public int doseUnclear = 0;        // 1 = the dose text could not be read as a number
        public int favourite = 0;          // 1 = pinned to the favourites filter
        public int missedWindowMin = 120;  // how late a dose can be before it counts as missed
        public int food = 0;               // 0 = not recorded, 1 = before food, 2 = after food
        public int minGapMin = 0;          // shortest gap between two as-needed doses
        public String expiry = "";         // yyyy-MM-dd, empty = not recorded
        public String openedAt = "";       // yyyy-MM-dd for liquids, empty = not opened
        public int everyDays = 1;          // 1 = every day, 2 = every other day, 3 = every third
        public int stopWhenEmpty = 0;      // 1 = the course ends by itself when the stock hits zero
        public double priceBox = 0;        // what one box costs, 0 = not recorded
        public int stockTracked = 0;       // 1 = the balance is a real number the user keeps
        public String taperPlan = "";      // "days:units;days:units" for a tapering course
        public int packStrips = 0;    // strips inside one box, 0 = not recorded
        public int packTabs = 0;      // tablets inside one strip, 0 = not recorded
        public int threshold = 7;
        public long doctorId = 0;
        public String notes = "";
        public int active = 1;
        public int kind = 0;          // 0 = on a schedule, 1 = in the cabinet (stock only)
        public String useFor = "";    // what it is for, free text
        public String unit = "";      // \u0642\u0631\u0635 / \u0643\u0628\u0633\u0648\u0644\u0629 / \u0639\u0644\u0628\u0629 / \u0645\u0644 / \u0646\u0642\u0637\u0629
        public int asNeeded = 0;      // 1 = taken only when needed
        public int maxPerDay = 0;     // 0 = no limit recorded
        public long profileId = 1;    // whose cabinet this medicine is in
    }

    public static class Time {
        public int hour = 8;
        public int minute = 0;
    }

    public static class Dose {
        public long id = 0;
        public long medId = 0;
        public String at = "";        // yyyy-MM-dd HH:mm
        public int status = 0;        // 0 pending, 1 taken, 2 missed, 3 skipped
        public String takenAt = "";
        public long versionId = 0;   // the schedule version this dose belongs to
        public int kind = 0;         // 0 = scheduled, 1 = taken when needed
        public double units = 0;     // amount this dose carries, 0 = the medicine's default
        public String medName = "";
        public String medDose = "";
        public int food = 0;         // the medicine's food timing at read time
        public String profileName = "";  // whose medicine this is, for the reminder
        public long profileId = 1;
    }

    /** One stretch of a medicine's schedule. A dose always points at the version it came from. */
    public static class Version {
        public long id = 0;
        public long medId = 0;
        public String startDay = "";   // yyyy-MM-dd, first day this version is in force
        public String endDay = "";     // yyyy-MM-dd, "" = still open
        public int mode = 0;           // 0 = fixed times, 1 = every N hours
        public int everyHours = 8;
        public int weekdays = 127;
        public String doseText = "";   // amount per dose, as it was written then
        public java.util.List<Time> times = new java.util.ArrayList<Time>();

        public boolean open() {
            return endDay == null || endDay.length() < 10;
        }
    }

    public static class Doctor {
        public long id = 0;
        public String name = "";
        public String specialty = "";
        public String phone = "";
        public String lastVisit = "";
        public String nextVisit = "";
        public String notes = "";
        public long profileId = 1;
    }

    public static class Symptom {
        public long id = 0;
        public String at = "";
        public String text = "";
        public int severity = 0;   // 0 = not rated, 1 = light ... 5 = severe
        public long profileId = 1;
    }

    /** One box bought: what he paid, and the day. */
    public static class Purchase {
        public long id = 0;
        public String at = "";        // yyyy-MM-dd
        public long medId = 0;
        public String name = "";      // the name as it was that day
        public double boxes = 0;
        public double units = 0;
        public double amount = 0;     // what the boxes cost together
        public long profileId = 1;
    }

    /** One saved doctor message: what was generated, and the two fields he wrote himself. */
    public static class Consultation {
        public long id = 0;
        public String at = "";        // yyyy-MM-dd
        public String general = "";   // how he felt
        public String side = "";      // side effects
        public String body = "";      // the whole message as saved
        public long doctorId = 0;
        public long profileId = 1;
    }

    /** A change the app recorded when it happened, so the doctor message can date it later. */
    public static class Event {
        public long id = 0;
        public long medId = 0;
        public String name = "";
        public String at = "";        // yyyy-MM-dd HH:mm
        public String kind = "";      // pause, resume, stop, cadence, dose, empty
        public String note = "";
    }

    public static class Photo {
        public long id = 0;
        public String at = "";
        public String path = "";
        public String label = "";
        public long profileId = 1;
    }
}
