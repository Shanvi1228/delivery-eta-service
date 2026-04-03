"""Simulate delivery partner movement.

Run:
    python partner_sim.py
"""

import time

import requests

BASE_URL = "http://localhost:8080"
PARTNER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"  # Ravi
START_LAT, START_LNG = 12.9300, 77.6100  # near restaurant
END_LAT, END_LNG = 12.9400, 77.6200  # near customer
STEPS = 20
INTERVAL_SECONDS = 3


def interpolate(start: float, end: float, step: int, total_steps: int) -> float:
    if total_steps <= 1:
        return end
    ratio = step / (total_steps - 1)
    return start + (end - start) * ratio


def run_simulation() -> None:
    url = f"{BASE_URL}/api/partners/location"

    for i in range(STEPS):
        lat = interpolate(START_LAT, END_LAT, i, STEPS)
        lng = interpolate(START_LNG, END_LNG, i, STEPS)

        payload = {
            "partnerId": PARTNER_ID,
            "lat": lat,
            "lng": lng,
        }

        try:
            response = requests.post(url, json=payload, timeout=10)
            status = response.status_code
        except requests.RequestException:
            status = "REQUEST_FAILED"

        print(f"Step {i + 1}/{STEPS}: lat={lat:.6f} lng={lng:.6f} -> status={status}")

        if i < STEPS - 1:
            time.sleep(INTERVAL_SECONDS)

    print("Simulation complete. Partner has reached destination.")


if __name__ == "__main__":
    run_simulation()
