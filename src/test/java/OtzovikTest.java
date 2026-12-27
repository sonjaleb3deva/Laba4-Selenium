import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

public class OtzovikTest {
    WebDriver driver;
    final String URL = "https://otzovik.com";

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
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--disable-blink-features=AutomationControlled");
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

    // Сценарий 1
    @Test
    public void scenario1_searchYandexMetro() {
        driver.get(URL);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));

        WebElement input = wait.until(d -> d.findElements(By.cssSelector("input[name='search_text']"))
                .stream().filter(WebElement::isDisplayed).findFirst().orElse(null));



        input.click();
        for (char c : "яндекс".toCharArray()) {
            input.sendKeys(String.valueOf(c));
            try { Thread.sleep(200); } catch (InterruptedException ignored) {}
        }


        By itemLocator = By.xpath("//*[contains(normalize-space(.), 'Yandex Metro - программа для Android')"
                + " and not(.//*[contains(normalize-space(.), 'Yandex Metro - программа для Android')])]");
        WebElement item = new WebDriverWait(driver, Duration.ofSeconds(20))
                .until(ExpectedConditions.elementToBeClickable(itemLocator));
        shot("passed/o1_step1_dropdown");
        item.click();


        wait.until(ExpectedConditions.urlContains("yandex_metro"));
        WebElement title = wait.until(ExpectedConditions.visibilityOfElementLocated(By.tagName("h1")));
        Assert.assertTrue("Неверный заголовок: " + title.getText(),
                title.getText().contains("Yandex Metro"));

        WebElement count = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(text(),'Отзывов:')]")));
        String digits = count.getText().replaceAll("\\D", "");
        System.out.println("Найдено отзывов: " + digits);
        shot("passed/o1_step2_product_page");

        Assert.assertFalse("Количество отзывов не найдено", digits.isEmpty());
        Assert.assertTrue("Количество отзывов равно 0", Integer.parseInt(digits) > 0);
    }


    // Сценарий 2
    @Test
    public void scenario2_previewWithErrors() {
        driver.get(URL);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));


        wait.until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("a.header-postreview-btn"))).click();
        wait.until(ExpectedConditions.urlContains("postreview.php"));

        WebElement name = wait.until(ExpectedConditions.elementToBeClickable(
                By.xpath("//input[@type='text' and not(@name='search_text')]")));
        name.click();
        for (char c : "ботанический сад в кирове".toCharArray()) {
            name.sendKeys(String.valueOf(c));
            try { Thread.sleep(150); } catch (InterruptedException ignored) {}
        }

        By itemLocator = By.xpath("//*[contains(normalize-space(.), 'Ботанический сад ВятГУ')"
                + " and not(.//*[contains(normalize-space(.), 'Ботанический сад ВятГУ')])]");
        WebElement item = new WebDriverWait(driver, Duration.ofSeconds(20))
                .until(ExpectedConditions.elementToBeClickable(itemLocator));
        item.click();




        wait.until(ExpectedConditions.urlContains("pid="));
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(text(),'Общая оценка')]")));
        shot("passed/o2_step1_form_opened");

        WebElement title = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//input[contains(@placeholder,'Заголовок отзыва')]")));
        title.sendKeys("Хороший ботанический сад");
        WebElement previewBtn = wait.until(ExpectedConditions.presenceOfElementLocated(
                By.xpath("//*[self::button or self::a or self::input][contains(normalize-space(.),'Предпросмотр') or contains(@value,'Предпросмотр')]")));
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].scrollIntoView({block:'center'});", previewBtn);
        previewBtn.click();

        WebElement caption = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".dia-header .dia-caption")));
        shot("passed/o2_step2_errors_dialog");

        WebElement dialog = driver.findElement(By.xpath("//*[contains(@class,'dia-header')]/.."));
        String text = dialog.getAttribute("textContent");
        System.out.println("Диалоговое окно: " + text);

        Assert.assertTrue("Нет заголовка 'Внимание!'",
                caption.getAttribute("textContent").equalsIgnoreCase("Внимание!"));
        Assert.assertTrue("Нет сообщения об ошибках", text.contains("Обнаружены ошибки"));
    }

}
