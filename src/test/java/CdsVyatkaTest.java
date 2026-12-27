import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class CdsVyatkaTest {
    WebDriver driver;
    final String URL = "https://m.cdsvyatka.com";

    @Rule
    public TestWatcher watcher = new TestWatcher() {
        @Override
        protected void failed(Throwable e, Description description) {
            shot("failed/" + description.getMethodName());
        }

        @Override
        protected void finished(Description description) {
            if (driver != null) {
                driver.quit();
            }
        }
    };

    @Before
    public void setup() {
        // отключаем всплывающее окно с запросом геолокации
        org.openqa.selenium.chrome.ChromeOptions options = new org.openqa.selenium.chrome.ChromeOptions();
        java.util.Map<String, Object> prefs = new java.util.HashMap<>();
        prefs.put("profile.default_content_setting_values.geolocation", 2);
        options.setExperimentalOption("prefs", prefs);

        driver = new ChromeDriver(options);
        driver.manage().window().maximize();
    }

    public void shot(String fileName) {
        try {
            File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
            Path dst = Path.of("screenshots", fileName + ".png");
            Files.createDirectories(dst.getParent());
            Files.copy(src.toPath(), dst, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
        }
    }

    private void acceptCookies() {
        try {
            driver.findElement(By.xpath("//*[@id='cookie_notification']//*[self::button or self::input][contains(.,'Принять') or contains(@value,'Принять')]")).click();
        } catch (Exception ignored) {
        }
    }



    // Сценарий 1
    @Test
    public void scenario1_busInfoOnMap() {
        driver.get(URL);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        acceptCookies();

        // выбираем город и маршрут
        Select city = new Select(wait.until(ExpectedConditions.presenceOfElementLocated(By.id("id_CitySelect"))));
        city.selectByVisibleText("Киров");
        Select route = new Select(wait.until(ExpectedConditions.presenceOfElementLocated(By.id("id_MarshSelect"))));
        route.selectByValue("1001");
        shot("passed/c1_step1_route_selected");

        // показать на карте и ждем пока подгрузятся сами автобусы (не остановки)
        wait.until(ExpectedConditions.elementToBeClickable(By.id("id_buttonMap"))).click();
        wait.until(ExpectedConditions.urlContains("mobile_map.php"));

        List<WebElement> markers = new WebDriverWait(driver, Duration.ofSeconds(20)).until(d -> {
            List<WebElement> buses = d.findElements(By.cssSelector(".leaflet-marker-icon")).stream()
                    .filter(m -> {
                        String src = m.getAttribute("src");
                        return src == null || !src.contains("stop");
                    })
                    .collect(Collectors.toList());
            return buses.isEmpty() ? null : buses;
        });
        shot("passed/c1_step2_map");
        System.out.println("Найдено маркеров: " + markers.size());

        // кликаем по автобусам пока не откроется окно с инфой
        String info = null;
        for (WebElement m : markers) {
            try {
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", m);
                List<WebElement> popup = driver.findElements(By.cssSelector(".leaflet-popup-content"));
                if (!popup.isEmpty() && popup.get(0).getAttribute("textContent").contains("Автобус по маршруту")) {
                    info = popup.get(0).getAttribute("textContent");
                    break;
                }
            } catch (Exception ignored) {
            }
        }

        // ждём завершения анимации открытия карточки автобуса
        try { Thread.sleep(500); } catch (InterruptedException ignored) {}
        shot("passed/c1_step3_bus_info_good");


        System.out.println("Характеристики автобуса: " + info);

        Assert.assertNotNull("Окно с характеристиками автобуса не открылось", info);
        Assert.assertTrue("Не указана модель автобуса", info.contains("Модель"));
        Assert.assertTrue("Не указан гос. номер", info.contains("Гос. номер"));
    }


    // Сценарий 2: прогноз прибытия для троллейбуса 7 на остановке Социальный фонд
    @Test
    public void scenario2_prediction() {
        driver.get(URL);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        acceptCookies();

        // Киров и маршрут Трол 7
        new Select(wait.until(ExpectedConditions.presenceOfElementLocated(By.id("id_CitySelect"))))
                .selectByVisibleText("Киров");
        WebElement routeOption = wait.until(ExpectedConditions.presenceOfElementLocated(
                By.xpath("//select[@id='id_MarshSelect']/option[contains(., 'Тролл Т7')]")));

        new Select(driver.findElement(By.id("id_MarshSelect")))
                .selectByValue(routeOption.getAttribute("value"));

        // ждём стабил списка остановок и выбираем "Социальный фонд"
        wait.ignoring(StaleElementReferenceException.class).until(d -> {
            new Select(d.findElement(By.id("id_StopSelect"))).selectByValue("288");
            return true;
        });
        shot("passed/c2_step1_stop_selected");




        // нажимаем Прогноз и ждём результат
        wait.until(ExpectedConditions.elementToBeClickable(By.id("id_buttonPrediction"))).click();
        wait.until(ExpectedConditions.urlContains("prediction.php"));

        WebElement header = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(normalize-space(.),'Остановка:') "
                        + "and not(.//*[contains(normalize-space(.),'Остановка:')])]")));
        shot("passed/c2_step2_prediction");

        String body = driver.findElement(By.tagName("body")).getText();
        System.out.println("Страница прогноза:\n" + body);

        Assert.assertTrue("Не та остановка: " + header.getText(),
                header.getText().contains("Социальный фонд"));
        Assert.assertFalse("Прогнозов нет (нет троллейбусов на линии)",
                body.contains("Доступных прогнозов нет"));

        Matcher time = Pattern.compile("(\\d+)\\s*мин").matcher(body);
        Assert.assertTrue("Время ожидания не найдено", time.find());
        System.out.println("Через (мин): " + time.group(1));

        Matcher num = Pattern.compile("[А-ЯA-Z0-9\\s]{3,12}").matcher(body);
        Assert.assertTrue("Номер троллейбуса не найден", num.find());
    }


}
