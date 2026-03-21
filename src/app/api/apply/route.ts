import { NextResponse } from "next/server";

export async function POST(request: Request) {
  try {
    const body = await request.json();
    const { name, email, country, ageConfirmed } = body;

    if (!name || !email || !country || !ageConfirmed) {
      return NextResponse.json({ error: "Missing required fields" }, { status: 400 });
    }

    console.log("New application received:", body);
    return NextResponse.json({ success: true, message: "Application received successfully" });
  } catch {
    return NextResponse.json({ error: "Invalid request" }, { status: 400 });
  }
}
