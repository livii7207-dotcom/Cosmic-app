"use client";

import React, { useState } from "react";
import Section from "./Section";
import FormField from "./FormField";
import Button from "./Button";

interface FormData {
  name: string;
  email: string;
  country: string;
  experience: string;
  goals: string;
  ageConfirmed: boolean;
}

const initialFormData: FormData = {
  name: "",
  email: "",
  country: "",
  experience: "",
  goals: "",
  ageConfirmed: false,
};

export default function ApplicationForm() {
  const [formData, setFormData] = useState<FormData>(initialFormData);
  const [status, setStatus] = useState<"idle" | "submitting" | "success" | "error">("idle");

  const handleChange = (
    e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>
  ) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
  };

  const handleCheckbox = (e: React.ChangeEvent<HTMLInputElement>) => {
    setFormData((prev) => ({ ...prev, ageConfirmed: e.target.checked }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!formData.ageConfirmed) return;

    setStatus("submitting");

    try {
      const res = await fetch("/api/apply", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(formData),
      });

      if (res.ok) {
        setStatus("success");
        setFormData(initialFormData);
      } else {
        setStatus("error");
      }
    } catch {
      setStatus("error");
    }
  };

  return (
    <Section id="apply" className="bg-dark-900">
      <div className="max-w-2xl mx-auto">
        <div className="text-center mb-10">
          <h2 className="text-3xl md:text-4xl font-bold text-white mb-3">
            Ready to Start?
          </h2>
          <p className="text-gray-400 text-lg">
            Tell us a bit about yourself and we&apos;ll reach out with next steps.
          </p>
        </div>

        {status === "success" ? (
          <div className="bg-pink-500/10 border border-pink-500/30 rounded-2xl p-8 text-center space-y-3">
            <div className="text-4xl">✓</div>
            <h3 className="text-xl font-bold text-white">Application Sent!</h3>
            <p className="text-gray-300">
              Thanks for applying. Our team will review your info and reach out
              within 24–48 hours.
            </p>
            <Button variant="secondary" size="sm" onClick={() => setStatus("idle")}>
              Submit Another
            </Button>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-5">
            <div className="grid sm:grid-cols-2 gap-5">
              <FormField
                label="Name"
                name="name"
                placeholder="Your full name"
                required
                value={formData.name}
                onChange={handleChange}
              />
              <FormField
                label="Email"
                name="email"
                type="email"
                placeholder="you@email.com"
                required
                value={formData.email}
                onChange={handleChange}
              />
            </div>

            <div className="grid sm:grid-cols-2 gap-5">
              <FormField
                label="Country / Location"
                name="country"
                placeholder="e.g., United States"
                required
                value={formData.country}
                onChange={handleChange}
              />
              <FormField
                label="Experience Level"
                name="experience"
                as="select"
                value={formData.experience}
                onChange={handleChange}
                options={[
                  { value: "", label: "Select experience" },
                  { value: "new", label: "New — never streamed before" },
                  { value: "some", label: "Some experience" },
                  { value: "experienced", label: "Experienced model" },
                ]}
              />
            </div>

            <FormField
              label="Tell us about your goals"
              name="goals"
              as="textarea"
              placeholder="What are you hoping to achieve? Any questions for us?"
              value={formData.goals}
              onChange={handleChange}
            />

            {/* Age confirmation */}
            <div className="flex items-start gap-3">
              <input
                type="checkbox"
                id="ageConfirmed"
                checked={formData.ageConfirmed}
                onChange={handleCheckbox}
                required
                className="mt-1 w-4 h-4 rounded border-dark-400 bg-dark-700 text-pink-500 focus:ring-pink-500 focus:ring-offset-dark-900 accent-pink-500"
              />
              <label htmlFor="ageConfirmed" className="text-sm text-gray-300">
                I confirm that I am <strong className="text-white">18 years or older</strong> and
                agree to be contacted by XCamModels regarding my application.
              </label>
            </div>

            {status === "error" && (
              <div className="bg-red-500/10 border border-red-500/30 rounded-lg p-4 text-red-300 text-sm">
                Something went wrong. Please try again or contact us directly.
              </div>
            )}

            <Button
              type="submit"
              variant="primary"
              size="lg"
              className="w-full"
              disabled={status === "submitting" || !formData.ageConfirmed}
            >
              {status === "submitting" ? "Submitting..." : "Apply to XCamModels"}
            </Button>
          </form>
        )}
      </div>
    </Section>
  );
}
