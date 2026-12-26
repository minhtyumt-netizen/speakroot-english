"""Run with Python, Playwright and Chromium against a local or deployed static site."""
import os
import shutil
import sys

from playwright.sync_api import sync_playwright


def test_lessons(browser, base, topic, size, width):
    page = browser.new_page(viewport={"width": width, "height": 840})
    errors = []
    page.on("pageerror", lambda exc: errors.append(str(exc)))
    page.goto(f"{base}?topic={topic}", wait_until="domcontentloaded")
    main = page.locator("main")

    def click(selector):
        main.locator(selector).first.click()
        assert not errors, errors
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")

    def deck():
        return page.evaluate("""topic => JSON.parse(localStorage.getItem(
            'speakroot_vn_profile_v1')).topicProgress[topic].study.culture""", topic)

    for i in range(size):
        assert main.locator(".study-cover").is_visible()
        assert main.locator("[data-drill]").count() == 0
        assert main.locator(".tea-line:visible").count() >= 2
        if i == 1:
            page.reload(wait_until="domcontentloaded")
            assert deck()["at"] == i
        click(".lesson-foot .btn-primary")

    for i in range(size):
        correct = deck()["drills"][str(i)]["correct"]
        if i == 0:
            wrong = f'[data-drill="{1 - correct}"]'
            click(wrong)
            assert main.locator(".coach-feedback").is_visible()
            assert main.locator(".lesson-foot .btn-primary").is_disabled()
            click(wrong)
            prompt = main.locator(".study-panel > .coach-stack > p").first.inner_text()
            click("[data-variant]")
            assert main.locator(".study-panel > .coach-stack > p").first.inner_text() != prompt
            correct = deck()["drills"][str(i)]["correct"]
        click(f'[data-drill="{correct}"]')
        click(".lesson-foot .btn-primary")

    assert main.locator(".word-picture").is_visible()
    click("[data-map]")
    click('[data-topic-sec="quiz"]')
    assert main.locator("[data-topic-opt]").count() == 0
    assert main.locator('.coach-stack [data-topic-sec="vocab"]').is_visible()
    assert not errors, errors
    page.close()
    print(topic, "OK")


if __name__ == "__main__":
    url = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:4173/"
    with sync_playwright() as playwright:
        engine = playwright.chromium.launch(
            executable_path=os.environ.get("CHROMIUM") or shutil.which("chromium"))
        test_lessons(engine, url, "basic-intro", 4, 360)
        test_lessons(engine, url, "basic-greetings", 6, 1280)
        engine.close()
