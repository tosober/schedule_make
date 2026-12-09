// Written by Muhab Elkattawy (Section RB) and Lee Pacello (Section RO)
// We pledge our honor that we have abided by the Stevens Honor System

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.awt.Desktop;
import java.net.URI;
import java.net.URISyntaxException;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashMap;
import java.util.concurrent.StructuredTaskScope.TimeoutException;
import java.util.Comparator;

import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.devtools.NetworkInterceptor;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.remote.http.Filter;
import org.openqa.selenium.remote.http.HttpResponse;

// Written by Muhab Elkattawy BEGIN 
public class launcher{
    public static final Path CSV_FILE_PATH = Path.of("courses.csv");

    public static void main(String[] args) {
        // courses.csv was already scrapped, so the program will not attempt to scrape it.
        // scrape function opens chrome, does not work in github workspace
        HashMap<Integer, Section> courses = (!Files.exists(CSV_FILE_PATH))? scrape(CSV_FILE_PATH)
                                                                       : load_csv(CSV_FILE_PATH);

        // AI generated BEGIN
        Javalin.create(config -> {
            config.staticFiles.add("/public", Location.CLASSPATH);
            config.routes.get("/", ctx -> ctx.redirect("/index.html"));
            config.routes.get("/api/courses", ctx ->
                ctx.json(sorted_sections(courses))
            );
        }).start(7070);
        // AI generated END

        // If the program were running on your computer, this would open http://localhost:7070 on the user's default browser (Windows only)
        Desktop desktop = Desktop.getDesktop();
        try {
            desktop.browse(new URI("http://localhost:7070"));
        } catch (IOException | URISyntaxException e) {}
    }

    static HashMap<Integer, Section> scrape(final Path csv_path) {
        ChromeOptions options = new ChromeOptions();
        options.setExperimentalOption("detach", true);
        WebDriver driver = new ChromeDriver(options);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofMinutes(10));
        JavascriptExecutor js = (JavascriptExecutor) driver;

        HashMap<Integer, Section> courses = new HashMap<>();
        
        Filter json_filter = d -> req -> {
            HttpResponse response = d.execute(req);
            String content_type = response.getHeader("Content-Type");

            String uri = req.getUri();

            if (content_type != null 
                && (uri.contains("gateway.htmld") || uri.contains("faceted-search2"))) {

                try {
                    JsonNode listItems = new ObjectMapper().readTree(response.contentAsString())
                                        .path("body")
                                        .path("children")
                                        .path(0)
                                        .path("listItems");

                    for (JsonNode listItem : listItems) {
                        Section section = new Section();
                        JsonNode listItem_detail = listItem.path("detailResultFields");

                        section.id = listItem.path("id").asInt();
                        section.title = listItem.path("title")
                                    .path("instances")
                                    .path(0)
                                    .path("text").asText();
                        section.status = listItem.path("subtitles")
                                    .path(1)
                                    .path("instances")
                                    .path(0)
                                    .path("text").asText();
                        section.time_place = listItem_detail.path(0)             
                                    .path("instances")
                                    .path(0)
                                    .path("text").asText();
                        section.campus = listItem_detail.path(1)              
                                    .path("instances")
                                    .path(0)
                                    .path("text").asText();
                        section.instructor = listItem_detail.get(2)             
                                    .path("instances")
                                    .path(0) 
                                    .path("text").asText();
                        section.format = listItem_detail.path(3)               
                                    .path("instances")
                                    .path(0) 
                                    .path("text").asText();
                        section.delivery = listItem_detail.path(4)                
                                    .path("instances")
                                    .path(0)
                                    .path("text").asText();
                        section.enrolled_capacity = listItem_detail.path(5)
                                    .path("value").asText();

                        section.parse_time();
                        courses.put(section.id, section);
                        }
                } catch (Exception e) {}
                
            }

            return response;
        };

        NetworkInterceptor json_collector = new NetworkInterceptor(driver, json_filter);

        try {
            driver.get("https://wd5.myworkday.com/stevens/d/task/3005$3860.htmld");

            try {
                wait.until(ExpectedConditions.urlContains("wd5.myworkday.com/stevens/d/gateway.htmld?reloadToken="));
            } catch (TimeoutException e) {
                //System.err.println("Timed out at " + driver.getCurrentUrl());
            }

            long[] height = {(long)js.executeScript("return document.documentElement.scrollHeight"), 0};

            wait = new WebDriverWait(driver, Duration.ofSeconds(10));

            while (true) {
                js.executeScript("window.scrollTo(0, document.documentElement.scrollHeight);");

                try {
                    wait.until(d -> (long)js.executeScript("return document.documentElement.scrollHeight") > height[0]);
                } catch (TimeoutException e) {
                    //System.out.println(e.getMessage());
                    break;
                }

                height[1] = (long)js.executeScript("return document.documentElement.scrollHeight");
                if (height[1] <= height[0]) break;
                height[0] = height[1];
            }
        } catch (Exception e) {
            //e.printStackTrace();
        } finally {
            json_collector.close();
            save_to_csv(courses, CSV_FILE_PATH);
        }

        return courses;

    }

    // AI generated BEGIN
    static List<Section> sorted_sections(HashMap<Integer, Section> courses) {
        List<Section> list = new ArrayList<>(courses.values());
        list.sort(Comparator.comparing((Section s) -> s.title == null ? "" : s.title,
                                    String.CASE_INSENSITIVE_ORDER)
                            .thenComparingInt(s -> s.id));
    return list;
}
// AI generated END

    // Written by Muhab Elkattawy END

    // Lee Pacello BEGIN
    static void save_to_csv(HashMap<Integer, Section> courses, Path file_path) {
        try (BufferedWriter writer = Files.newBufferedWriter(file_path)) {
            writer.write("id,title,status,time_place,campus,instructor,format,delivery,enrolled_capacity");
            writer.newLine();

            for (Section section : sorted_sections(courses)) {
                section.sanitize_all();
                writer.write(String.join(",", 
                    String.valueOf(section.id),
                    section.title,
                    section.status,
                    section.time_place,
                    section.campus,
                    section.instructor,
                    section.format,
                    section.delivery,
                    section.enrolled_capacity));
                writer.newLine();
            }
        } catch (IOException e) {}
    }

    static HashMap<Integer, Section> load_csv(Path file_path) {
        HashMap<Integer, Section> courses = new HashMap<>();

        try (var parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get()
                                .parse(
                                Files.newBufferedReader(file_path))) {
            
            for (CSVRecord record : parser) {
                Section section = new Section();
                section.id = Integer.parseInt(record.get("id"));
                section.title = record.get("title");
                section.status = record.get("status");
                section.time_place = record.get("time_place");
                section.campus = record.get("campus");
                section.instructor = record.get("instructor");
                section.format = record.get("format");
                section.delivery = record.get("delivery");
                section.enrolled_capacity = record.get("enrolled_capacity");
                section.parse_time();
                courses.put(section.id, section);
            }
        } catch (IOException e) {}
        

        return courses;
    }
}

class Section {
    int id;
    String title;
    String status;
    String time_place;
    String campus;
    String instructor;
    String format;
    String delivery;
    String enrolled_capacity;

    // Removes characters incomptabile with CSV
    void sanitize_all() {
        title = sanitize(title);
        status = sanitize(status);
        time_place = sanitize(time_place);
        campus = sanitize(campus);
        instructor = sanitize(instructor);
        format = sanitize(format);
        delivery = sanitize(delivery);
        enrolled_capacity = sanitize(enrolled_capacity);
    }

    private static String sanitize(String s) {
        if (s == null) return "";
        return s.replace(",", " ")
                .replace("\n", " ")
                .replace("\r", " ");
    }

    
    // Function names must "get" + Some Capitalized Word
    // Otherwise, Javalin will not find these functions.
    public int getId() {
        return id;
    }
    public String getTitle() {
        return title;
    }
    public String getStatus() {
        return status;
    }
    public String getTime_place() {
        return time_place;
    }
    public String getCampus() {
        return campus;
    }
    public String getInstructor() {
        return instructor;
    }
    public String getFormat() {
        return format;
    }
    public String getDelivery() {
        return delivery;
    }
    public String getEnrolled_capacity() {
        return enrolled_capacity;
    }
    public List<Integer> getDays() {
        return days;
    }
    public int getStart() {
        return start;
    }
    public int getEnd() {
        return end;
    }

// Written by Lee Pacello END

// AI generated BEGIN
    List<Integer> days = new ArrayList<>(); // Monday = 0, Sunday = 6
    int start;
    int end;
    
    private static final Pattern MEETING_PATTERN = Pattern.compile(
        "^\\s*.*?\\s*\\|\\s*" +
        "((?:Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday)" +
        "(?:\\s*/\\s*(?:Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday))*)" +
        "\\s*\\|\\s*" +
        "(\\d{1,2}:\\d{2}\\s*[AP]M)\\s*-\\s*(\\d{1,2}:\\d{2}\\s*[AP]M)\\s*$",
        Pattern.CASE_INSENSITIVE
    );

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    void parse_time() {
        if (time_place == null || time_place.isBlank()) {
            throw new IllegalArgumentException("Meeting time is missing");
        }
        Matcher matcher = MEETING_PATTERN.matcher(time_place);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Unrecognized meeting time: " + time_place);
        }
        days.clear();
        for (String dayName : matcher.group(1).split("\\s*/\\s*")) {
            days.add(DayOfWeek.valueOf(dayName.toUpperCase(Locale.ROOT)).getValue() - 1);
        }
        LocalTime startTime = LocalTime.parse(
            matcher.group(2).trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT),
            TIME_FORMAT
        );
        LocalTime endTime = LocalTime.parse(
            matcher.group(3).trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT),
            TIME_FORMAT
        );
        start = startTime.getHour() * 60 + startTime.getMinute();
        end = endTime.getHour() * 60 + endTime.getMinute();
    }
// AI generated END
}
