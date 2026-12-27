import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;

import java.util.List;
import java.util.stream.Collectors;
import org.openqa.selenium.chrome.ChromeOptions;

import org.openqa.selenium.Alert;
import org.openqa.selenium.TimeoutException;




public class SeleniumTest {
    WebDriver driver;
    final String URL = "https://old.vyatsu.ru";

    // скрин при падении теста и закрытые браузера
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
        driver = new ChromeDriver();
        driver.manage().window().maximize();
    }

    public void shot(String fileName) {
        try {
            File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
            Path dst = Path.of("screenshots", fileName + ".png");
            Files.createDirectories(dst.getParent());
            Files.copy(src.toPath(), dst, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.out.println("Не удалось сохранить скриншот: " + e.getMessage());
        }
    }

    @Test
    public void titleTest() {
        driver.get(URL);
        shot("passed/titleTest");
        Assert.assertEquals("Официальный сайт ВятГУ", driver.getTitle());
    }

    // сценарий 1
    @Test
    public void scenario1_educationalStandards() {
        driver.get(URL);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));

        WebElement firstLi = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[@id=\"jsddm\"]/li[1]")));
        Actions action = new Actions(driver);
        action.moveToElement(firstLi).perform();
        shot("passed/s1_step1_menu_opened");

        WebElement targetMenuItem = wait.until(ExpectedConditions.elementToBeClickable(
                By.xpath("//*[@id=\"jsddm\"]/li[1]//ul/li[contains(., \"Образовательные стандарты\")]")));
        targetMenuItem.click();

        wait.until(ExpectedConditions.urlContains("eduStandarts"));
        shot("passed/s1_step2_standards_page");

        Assert.assertTrue("Открыта неверная страница: " + driver.getCurrentUrl(),
                driver.getCurrentUrl().contains("eduStandarts"));
    }


    // сценарий 2
    @Test
    public void scenario2_searchVacation() {
        driver.get(URL);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));

        WebElement searchInput = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("input[name='query']")));
        searchInput.sendKeys("отпуск");
        shot("passed/s2_step1_query_entered");

        searchInput.sendKeys(Keys.ENTER);

        // обработка предупреждения браузера "Форма не защищена"
        try {
            new WebDriverWait(driver, Duration.ofSeconds(4))
                    .until(ExpectedConditions.titleContains("Форма не защищена"));
            driver.findElement(By.id("proceed-button")).click();
        } catch (Exception e) {
            // Если кнопка системной страницы заблокирована или заглушки не было,
            if (driver.getTitle().contains("Форма не защищена")) {
                driver.get("https://old.vyatsu.ru");
            }
        }


        wait.until(ExpectedConditions.urlContains("search"));
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(text(),'Результаты поиска')]")));
        shot("passed/s2_step2_results");


        List<WebElement> results = driver.findElements(By.tagName("a")).stream()
                .filter(a -> a.getText().toLowerCase().contains("отпуск"))
                .collect(Collectors.toList());

        System.out.println("Найдено результатов: " + results.size());
        Assert.assertFalse("Результаты поиска пусты", results.isEmpty());
    }



    // сценарий 3

    private String subscribe(String email, String shotName) {
        driver.get(URL);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));

        wait.until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("a[href='/studentu-1.html']"))).click();

        WebElement input = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("email-input")));
        input.click();
        input.clear();
        input.sendKeys(email);
        shot("passed/" + shotName + "_step1_email_entered");

        wait.until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("form[action='/subscription/add'] input[type='submit']"))).click();



        String text;
        try {
            Alert alert = new WebDriverWait(driver, Duration.ofSeconds(8))
                    .until(ExpectedConditions.alertIsPresent());
            text = alert.getText();
            alert.accept();
        } catch (TimeoutException e) {
            wait.until(ExpectedConditions.urlContains("/subscription/add"));
            text = driver.findElement(By.tagName("body")).getText();
        }

        shot("passed/" + shotName + "_step2_result");
        System.out.println("Результат для " + email + ": " + text);
        return text;
    }

    @Test
    public void scenario3_subscribeValidEmail() {
        String email = "lebedeva." + System.currentTimeMillis() + "@mail.ru";
        String text = subscribe(email, "s3_valid");
        Assert.assertTrue("Неожиданное сообщение: " + text,
                text.contains("успешно добавлен в список рассылки"));
    }


    @Test
    public void scenario3_subscribeInvalidEmail() {
        String text = subscribe("abc@", "s3_invalid");
        Assert.assertTrue("Неожиданное сообщение: " + text,
                text.contains("Неправильно введен e-mail"));
    }


}
