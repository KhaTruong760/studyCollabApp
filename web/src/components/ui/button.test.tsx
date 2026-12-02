import { afterEach, describe, expect, it } from "vitest"
import { cleanup, render, screen } from "@testing-library/react"

import { Button } from "@/components/ui/button"

afterEach(() => {
  cleanup()
})

describe("Button", () => {
  it("renders a button with the default variant and size", () => {
    render(<Button>Save</Button>)

    const button = screen.getByRole("button", { name: "Save" })

    expect(button.getAttribute("data-variant")).toBe("default")
    expect(button.getAttribute("data-size")).toBe("default")
    expect(button.className).toContain("bg-primary")
  })

  it("applies the chosen variant", () => {
    render(<Button variant="destructive">Delete</Button>)

    const button = screen.getByRole("button", { name: "Delete" })

    expect(button.getAttribute("data-variant")).toBe("destructive")
    expect(button.className).toContain("text-destructive")
  })

  it("renders its child element instead of a button when asChild is set", () => {
    render(
      <Button asChild>
        <a href="https://example.com">Rooms</a>
      </Button>
    )

    const link = screen.getByRole("link", { name: "Rooms" })

    expect(link.tagName).toBe("A")
    expect(link.getAttribute("data-slot")).toBe("button")
  })
})
