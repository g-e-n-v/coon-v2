import "./style.css";
import "@fontsource-variable/lexend";
import "@fontsource-variable/roboto-mono";

import { createRouter, RouterProvider } from "@tanstack/react-router";
import { createRoot } from "react-dom/client";

import { routeTree } from "./route-tree.gen";

const router = createRouter({ routeTree });

createRoot(document.getElementById("root")!).render(<RouterProvider router={router} />);
